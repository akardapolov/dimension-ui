package ru.dimension.ui.component.chart.realtime;

import static ru.dimension.ui.component.chart.RangeUtils.getSubRangeSize;

import java.awt.BorderLayout;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JTextField;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.exception.BeginEndWrongOrderException;
import ru.dimension.db.exception.GanttColumnNotSupportedException;
import ru.dimension.db.exception.SqlColMetadataException;
import ru.dimension.db.model.OrderBy;
import ru.dimension.db.model.filter.CompositeFilter;
import ru.dimension.db.model.output.StackedColumn;
import ru.dimension.db.model.output.GanttColumnCount;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.component.chart.ChartConfig;
import ru.dimension.ui.component.chart.SeriesSelectionPanel;
import ru.dimension.ui.component.chart.RangeUtils;
import ru.dimension.ui.component.chart.RangeUtils.TimeRange;
import ru.dimension.ui.helper.FilterHelper;
import ru.dimension.ui.exception.SeriesExceedException;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.chart.ChartRange;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.chart.ChartType;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.gui.ChartInfo;
import ru.dimension.ui.model.view.SeriesType;
import ru.dimension.ui.state.SqlQueryState;

@Log4j2
public class ServerRealtimeSCP extends RealtimeSCP {

  private final QueryInfo queryInfo;
  private final ChartInfo chartInfo;
  private final Metric metric;

  protected Map<CProfile, LinkedHashSet<String>> topMapSelected;

  private boolean noDataFound = false;
  private TimeRange currentTimeRange = new TimeRange(0, 0);


  public ServerRealtimeSCP(SqlQueryState sqlQueryState,
                           DStore dStore,
                           ChartConfig config,
                           ProfileTaskQueryKey profileTaskQueryKey) {
    this(sqlQueryState, dStore, config, profileTaskQueryKey, null);
  }

  public ServerRealtimeSCP(SqlQueryState sqlQueryState,
                           DStore dStore,
                           ChartConfig config,
                           ProfileTaskQueryKey profileTaskQueryKey,
                           Map<CProfile, LinkedHashSet<String>> topMapSelected) {
    super(config, profileTaskQueryKey);

    super.setSqlQueryState(sqlQueryState);
    super.setDStore(dStore);

    this.chartInfo = config.getChartInfo();
    this.queryInfo = config.getQueryInfo();
    this.metric = config.getMetric();

    this.dataHandler = initFunctionDataHandler(profileTaskQueryKey, metric, queryInfo, dStore);

    if (topMapSelected != null) {
      if (topMapSelected.values().stream().allMatch(LinkedHashSet::isEmpty)) {
        this.topMapSelected = null;
        this.dataHandler.setFilter(null);
      } else {
        this.topMapSelected = topMapSelected;
        this.dataHandler.setFilter(topMapSelected);
      }
    }
  }

  @Override
  public void initialize() {
    log.info(getHourMinSec(queryInfo.getDeltaLocalServerTime()));

    disablePlotUpdates();

    try {
      long serverTimeMillis = System.currentTimeMillis() - queryInfo.getDeltaLocalServerTime();
      long rangeStart = serverTimeMillis - (chartInfo.getRangeRealtime().getMinutes() * 60 * 1000L);

      ChartRange chartRange = new ChartRange(rangeStart, serverTimeMillis);

      try {
        if (GroupFunction.COUNT.equals(metric.getGroupFunction())) {
          List<String> distinct = getDistinct(dStore,
                                              queryInfo.getName(),
                                              metric.getYAxis(),
                                              chartRange,
                                              MAX_SERIES);

          boolean useCustom = distinct.size() > THRESHOLD_SERIES;

          if (useCustom) {
            seriesType = SeriesType.CUSTOM;

            int showSeries = SHOW_SERIES;

            if (seriesSelectionPanel == null) {
              seriesSelectionPanel = new SeriesSelectionPanel(this::runAction);
            }

            List<GanttColumnCount> ganttColumns = getGanttColumns(dStore,
                                                                  queryInfo.getName(),
                                                                  metric.getYAxis(),
                                                                  chartRange);

            seriesSelectionPanel.initializeTable(distinct, ganttColumns, showSeries);

            List<String> checkBoxSelected = getCheckBoxSelected();
            this.topMapSelected = new HashMap<>() {{
              put(config.getMetric().getYAxis(), new LinkedHashSet<>(checkBoxSelected));
            }};
            this.dataHandler.setFilter(topMapSelected);

            series.clear();
            series.addAll(checkBoxSelected);
          } else {
            seriesType = SeriesType.COMMON;
            series.addAll(distinct);
          }
        } else {
          seriesType = SeriesType.COMMON;
          series.add(metric.getYAxis().getColName());
        }
      } catch (BeginEndWrongOrderException e) {
        log.error("Error fetching distinct series", e);
      }

      if (seriesType == SeriesType.CUSTOM) {
        initializeWithSeriesTable();
      } else {
        initializeGUI();
      }

      try {
        initializeChartData(rangeStart, serverTimeMillis);
      } catch (SqlColMetadataException | BeginEndWrongOrderException e) {
        log.error("Error initializing chart data", e);
        throw new RuntimeException(e);
      }
    } finally {
      enablePlotUpdates();
    }
  }


  private List<GanttColumnCount> getGanttColumns(DStore dStore,
                                                 String tableName,
                                                 CProfile yAxisColumn,
                                                 ChartRange chartRange) {
    try {
      return dStore.getGanttCount(tableName, yAxisColumn, yAxisColumn, null, chartRange.getBegin(), chartRange.getEnd());
    } catch (SqlColMetadataException | BeginEndWrongOrderException | GanttColumnNotSupportedException e) {
      log.error("Error fetching gantt counts", e);
      return Collections.emptyList();
    }
  }

  protected void setCustomFilter() {
    if (seriesType == SeriesType.CUSTOM) {
      Set<String> newSelection = new HashSet<>(getCheckBoxSelected());

      if (topMapSelected != null) {
        topMapSelected.clear();
        topMapSelected.putIfAbsent(metric.getYAxis(), new LinkedHashSet<>(newSelection));
      } else {
        topMapSelected = new HashMap<>() {{
          put(metric.getYAxis(), new LinkedHashSet<>(newSelection));
        }};
      }

      dataHandler.setFilter(topMapSelected);
    }
  }

  @Override
  protected void onApplySelectionStart() {
    dataUpdateLock.lock();
    disablePlotUpdates();
  }

  @Override
  protected void onApplySelectionFinish() {
    try {
      enablePlotUpdates();
    } finally {
      if (dataUpdateLock.isHeldByCurrentThread()) {
        dataUpdateLock.unlock();
      }
    }
  }

  protected void applySelection(Set<String> newSelection) {
    clearSeriesColor();

    series.clear();
    series.addAll(newSelection);

    setCustomFilter();

    if (detailAndAnalyzeHolder != null) {
      detailAndAnalyzeHolder.detailAction().cleanMainPanel();
    }

    reloadDataForCurrentRange();

    if (detailAndAnalyzeHolder != null) {
      detailAndAnalyzeHolder.detailAction().cleanMainPanel();
      detailAndAnalyzeHolder.customAction().setCustomSeriesFilter(topMapSelected, getSeriesColorMap());
    }
  }

  @Override
  protected void applyEmptySelection() {
    super.applyEmptySelection();
    if (topMapSelected != null) {
      topMapSelected.computeIfAbsent(metric.getYAxis(), k -> new LinkedHashSet<>()).clear();
      dataHandler.setFilter(topMapSelected);
    }
  }

  protected void initializeWithSeriesTable() {
    this.setLayout(new BorderLayout());
    this.add(stackedChart.getChartPanel(), BorderLayout.CENTER);
    this.add(seriesSelectionPanel, BorderLayout.EAST);

    seriesSelectionPanel.setLegendVisible(seriesTableLegendVisible);

    this.revalidate();
    this.repaint();
  }

  @Override
  protected void reloadDataForCurrentRange() {
    try {
      long serverTimeMillis = System.currentTimeMillis() - queryInfo.getDeltaLocalServerTime();
      long rangeStart = serverTimeMillis - (chartInfo.getRangeRealtime().getMinutes() * 60 * 1000L);

      stackedChart.deleteAllSeriesData(chartInfo.getRangeRealtime().getMinutes());

      List<StackedColumn> sColumnList = dataHandler.handleFunctionComplex(rangeStart, serverTimeMillis);
      fillSeriesAnalyze(sColumnList);

      if (!series.isEmpty()) {
        fillChart(serverTimeMillis, chartInfo.getRangeRealtime().getMinutes());
      }
    } catch (Exception e) {
      log.error("Error reloading data", e);
    }
  }

  @Override
  public Map<CProfile, LinkedHashSet<String>> getFilter() {
    return topMapSelected;
  }

  @Override
  public void reinitializeChartInCustomMode() {
    runCustomModeReinitialization(this::doReinitializeChartInCustomMode);
  }

  @Override
  public void requestCustomMode() {
    scheduleCustomModeReinitialization(this::doReinitializeChartInCustomMode);
  }

  private void doReinitializeChartInCustomMode() {
    dataUpdateLock.lock();
    try {
      disablePlotUpdates();

      runOnEdt(() -> {
        this.removeAll();
        series.clear();
        clearSeriesColor();
      });

      seriesType = SeriesType.CUSTOM;

      initializeSeriesComponents();

      runOnEdt(() -> {
        if (detailAndAnalyzeHolder != null) {
          detailAndAnalyzeHolder.detailAction().cleanMainPanel();
        }
      });

      reloadDataForCurrentRange();

      runOnEdt(() -> {
        if (detailAndAnalyzeHolder != null) {
          detailAndAnalyzeHolder.detailAction().cleanMainPanel();
          detailAndAnalyzeHolder.customAction().setCustomSeriesFilter(topMapSelected, getSeriesColorMap());
        }
      });
    } finally {
      try {
        enablePlotUpdates();
      } finally {
        dataUpdateLock.unlock();
      }
    }
  }

  private void initializeSeriesComponents() {
    try {
      long serverTimeMillis = System.currentTimeMillis() - queryInfo.getDeltaLocalServerTime();
      long rangeStart = serverTimeMillis - (chartInfo.getRangeRealtime().getMinutes() * 60 * 1000L);
      ChartRange chartRange = new ChartRange(rangeStart, serverTimeMillis);

      List<String> distinct = fetchDistinctSeries(chartRange);

      int showSeries = SHOW_SERIES;
      if (topMapSelected != null && topMapSelected.containsKey(metric.getYAxis())) {
        List<String> combined = new ArrayList<>(topMapSelected.get(metric.getYAxis()));
        for (String value : distinct) {
          if (!combined.contains(value)) {
            combined.add(value);
          }
        }
        distinct = combined;
        showSeries = topMapSelected.get(metric.getYAxis()).size();
      }

      List<GanttColumnCount> ganttColumns = getGanttColumns(dStore, queryInfo.getName(), metric.getYAxis(), chartRange);

      List<String> tableDistinct = distinct;
      int tableShowSeries = showSeries;

      runOnEdt(() -> {
        if (seriesSelectionPanel == null) {
          seriesSelectionPanel = new SeriesSelectionPanel(this::runAction);
        }

        seriesSelectionPanel.initializeTable(tableDistinct, ganttColumns, tableShowSeries);

        series.clear();
        series.addAll(getCheckBoxSelected());
        setCustomFilter();

        initializeWithSeriesTable();
      });
    } catch (BeginEndWrongOrderException e) {
      log.error("Error reinitializing chart", e);
    }
  }

  private List<String> fetchDistinctSeries(ChartRange chartRange) throws BeginEndWrongOrderException {
    if (topMapSelected != null) {
      CompositeFilter compositeFilter = FilterHelper.toCompositeFilter(topMapSelected);

      return dStore.getDistinct(
          queryInfo.getName(),
          metric.getYAxis(),
          OrderBy.DESC,
          compositeFilter,
          MAX_SERIES,
          chartRange.getBegin(),
          chartRange.getEnd());
    } else {
      return dStore.getDistinct(
          queryInfo.getName(),
          metric.getYAxis(),
          OrderBy.DESC,
          null,
          MAX_SERIES,
          chartRange.getBegin(),
          chartRange.getEnd()
      );
    }
  }

  public SeriesType getSeriesType() {
    return seriesType;
  }

  public JTextField getSeriesSearch() {
    if (seriesSelectionPanel == null) {
      return null;
    }
    return seriesSelectionPanel.getSeriesSearch();
  }

  private void initializeChartData(long rangeStart, long serverTimeMillis)
      throws SqlColMetadataException, BeginEndWrongOrderException {
    List<StackedColumn> sColumnList = dataHandler.handleFunctionComplex(rangeStart, serverTimeMillis);
    fillSeriesAnalyze(sColumnList);

    if (series.isEmpty()) {
      handleEmptySeriesCase(rangeStart, serverTimeMillis);
    } else {
      sColumnList = dataHandler.handleFunctionComplex(rangeStart, serverTimeMillis);
      fillSeriesAnalyze(sColumnList);
      fillChart(serverTimeMillis, chartInfo.getRangeRealtime().getMinutes());
    }
  }

  private void handleEmptySeriesCase(long rangeStart, long serverTimeMillis)
      throws SqlColMetadataException, BeginEndWrongOrderException {
    long last = dStore.getLast(queryInfo.getName(), Long.MIN_VALUE, Long.MAX_VALUE);

    if (last != 0) {
      log.info("Get data from history");
      if (last < rangeStart) {
        List<StackedColumn> sColumnList = dataHandler.handleFunctionComplex(last - getRangeRealTime(chartInfo), last);
        fillSeriesAnalyze(sColumnList);
        fillChartEmpty(serverTimeMillis, chartInfo.getRangeRealtime().getMinutes());
      }
    } else {
      noDataFound = true;

      currentTimeRange = new TimeRange(serverTimeMillis - chartInfo.getPullTimeoutClient() * 1000L, serverTimeMillis);
      log.info("No data found in history");
    }
  }

  protected void fillChart(long serverTimeMillis, int rangeMinutes) {
    processTimeRanges(serverTimeMillis, rangeMinutes, false);
  }

  protected void fillChartEmpty(long serverTimeMillis,
                                int rangeMinutes) {
    List<TimeRange> ranges = RangeUtils.calculateRanges(serverTimeMillis, rangeMinutes);

    for (TimeRange range : ranges) {
      if (!updateCurrentTimeRange(range)) {
        break;
      }

      if (ChartType.LINEAR.equals(metric.getChartType())) {
        stackedChart.addSeriesValue(range.getStart(), 0.0, metric.getYAxis().getColName());
      } else {
        addZeroValuesForAllSeries(range.getStart());
      }

      if (sqlQueryState.getLastTimestamp(profileTaskQueryKey) == range.getEnd()) {
        break;
      }
    }
  }

  @Override
  public void loadData() {
    if (reinitInProgress.get()) {
      return;
    }
    if (seriesType == SeriesType.CUSTOM && series.isEmpty()) {
      return;
    }
    if (!dataUpdateLock.tryLock()) {
      return;
    }

    try {
      disablePlotUpdates();

      int subRangeSize = getSubRangeSize(chartInfo.getRangeRealtime().getMinutes());
      long serverTimeMillis = System.currentTimeMillis() - queryInfo.getDeltaLocalServerTime();
      long startRange = currentTimeRange.getEnd() + 1;

      if (noDataFound) {
        long last = dStore.getLast(queryInfo.getName(), startRange, serverTimeMillis);

        if (last != 0) {
          List<StackedColumn> sColumnList;
          try {
            sColumnList = dataHandler.handleFunctionComplex(serverTimeMillis - getRangeRealTime(chartInfo), serverTimeMillis);
          } catch (BeginEndWrongOrderException | SqlColMetadataException e) {
            throw new RuntimeException(e);
          }
          fillSeriesAnalyze(sColumnList);
          fillChartEmpty(currentTimeRange.getStart(), chartInfo.getRangeRealtime().getMinutes());

          noDataFound = false;
        } else {
          noDataFound = true;

          currentTimeRange = new TimeRange(serverTimeMillis - chartInfo.getPullTimeoutClient() * 1000L, serverTimeMillis);
          log.info("No data found");
        }
      }

      while (startRange < sqlQueryState.getLastTimestamp(profileTaskQueryKey)) {
        long endRange = startRange + subRangeSize;
        TimeRange range = new TimeRange(startRange, endRange);

        if (!updateCurrentTimeRange(range)) break;

        double k = chartInfo.getRangeRealtime().getMinutes();

        boolean applyFilter = topMapSelected != null
            && !topMapSelected.isEmpty()
            && topMapSelected.values().stream().anyMatch(set -> !set.isEmpty());

        if (applyFilter) {
          dataHandler.handleFunction(range.getStart(), range.getEnd(), k, series, topMapSelected, stackedChart);
        } else {
          dataHandler.handleFunction(range.getStart(), range.getEnd(), false, range.getStart(), k, series, stackedChart);
        }

        startRange = endRange + 1;

        if (sqlQueryState.getLastTimestamp(profileTaskQueryKey) == range.getEnd()) {
          break;
        }
      }

      stackedChart.deleteAllSeriesData(chartInfo.getRangeRealtime().getMinutes());
      reportRealtimeLoadSuccess();
    } catch (SeriesExceedException e) {
      throw e;
    } catch (Exception e) {
      reportRealtimeLoadError("Realtime loadData failed: table=" + queryInfo.getName()
                                  + ", mode=server, currentTimeRange=" + currentTimeRange, e);
    } finally {
      try {
        enablePlotUpdates();
      } finally {
        dataUpdateLock.unlock();
      }
    }
  }

  private void processTimeRanges(long serverTimeMillis, int rangeMinutes, boolean fillEmpty) {
    List<TimeRange> ranges = RangeUtils.calculateRanges(serverTimeMillis, rangeMinutes);
    double k = rangeMinutes;

    for (TimeRange range : ranges) {
      if (!updateCurrentTimeRange(range)) break;

      if (fillEmpty) {
        if (ChartType.LINEAR.equals(metric.getChartType())) {
          stackedChart.addSeriesValue(range.getStart(), 0.0, metric.getYAxis().getColName());
        } else {
          addZeroValuesForAllSeries(range.getStart());
        }
      } else {
        boolean applyFilter = topMapSelected != null
            && !topMapSelected.isEmpty()
            && topMapSelected.values().stream().anyMatch(set -> !set.isEmpty());

        if (applyFilter) {
          dataHandler.handleFunction(range.getStart(), range.getEnd(), k, series, topMapSelected, stackedChart);
        } else {
          dataHandler.handleFunction(range.getStart(), range.getEnd(), false, range.getStart(), k, series, stackedChart);
        }
      }

      if (sqlQueryState.getLastTimestamp(profileTaskQueryKey) == range.getEnd()) {
        break;
      }
    }
  }

  private boolean updateCurrentTimeRange(TimeRange range) {
    if (sqlQueryState.getLastTimestamp(profileTaskQueryKey) >= range.getEnd()) {
      this.currentTimeRange = range;
      return true;
    }
    return false;
  }

  private void addZeroValuesForAllSeries(long xValue) {
    series.forEach(seriesName -> {
      try {
        stackedChart.addSeriesValue(xValue, 0.0, seriesName);
      } catch (Exception exception) {
        log.info(exception);
      }
    });
  }

}