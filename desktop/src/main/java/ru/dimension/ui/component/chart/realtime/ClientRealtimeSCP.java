package ru.dimension.ui.component.chart.realtime;

import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.exception.BeginEndWrongOrderException;
import ru.dimension.db.exception.GanttColumnNotSupportedException;
import ru.dimension.db.exception.SqlColMetadataException;
import ru.dimension.db.model.OrderBy;
import ru.dimension.db.model.filter.CompositeFilter;
import ru.dimension.db.model.output.BlockKeyTail;
import ru.dimension.db.model.output.GanttColumnCount;
import ru.dimension.db.model.output.StackedColumn;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.component.chart.ChartConfig;
import ru.dimension.ui.component.chart.ChartDataLoader;
import ru.dimension.ui.component.chart.SeriesSelectionPanel;
import ru.dimension.ui.helper.FilterHelper;
import ru.dimension.ui.exception.SeriesExceedException;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.chart.ChartRange;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.view.SeriesType;
import ru.dimension.ui.state.SqlQueryState;

@Log4j2
public class ClientRealtimeSCP extends RealtimeSCP {

  private final ChartDataLoader chartDataLoader;
  protected Map<CProfile, LinkedHashSet<String>> topMapSelected;


  public ClientRealtimeSCP(SqlQueryState sqlQueryState,
                           DStore dStore,
                           ChartConfig config,
                           ProfileTaskQueryKey profileTaskQueryKey) {
    this(sqlQueryState, dStore, config, profileTaskQueryKey, null);
  }

  public ClientRealtimeSCP(SqlQueryState sqlQueryState,
                           DStore dStore,
                           ChartConfig config,
                           ProfileTaskQueryKey profileTaskQueryKey,
                           Map<CProfile, LinkedHashSet<String>> topMapSelected) {
    super(config, profileTaskQueryKey);

    super.setSqlQueryState(sqlQueryState);
    super.setDStore(dStore);

    this.dataHandler = initFunctionDataHandler(profileTaskQueryKey, config.getMetric(), config.getQueryInfo(), dStore);

    if (topMapSelected != null) {
      if (topMapSelected.values().stream().allMatch(LinkedHashSet::isEmpty)) {
        this.topMapSelected = null;
        this.dataHandler.setFilter(null);
      } else {
        this.topMapSelected = topMapSelected;
        this.dataHandler.setFilter(topMapSelected);
      }
    }

    chartDataLoader = new ChartDataLoader(config.getMetric(), config.getChartInfo(), stackedChart, dataHandler, true);
  }

  @Override
  public void initialize() {
    log.info(getHourMinSec(config.getQueryInfo().getDeltaLocalServerTime()));

    disablePlotUpdates();

    try {
      ChartRange chartRange = getBeginEndRange();

      try {
        if (GroupFunction.COUNT.equals(config.getMetric().getGroupFunction())) {
          List<String> distinct = dStore.getDistinct(
              config.getQueryInfo().getName(),
              config.getMetric().getYAxis(),
              OrderBy.DESC,
              null,
              MAX_SERIES,
              chartRange.getBegin(),
              chartRange.getEnd()
          );

          boolean useCustom = distinct.size() > THRESHOLD_SERIES;
          if (useCustom) {
            seriesType = SeriesType.CUSTOM;
            int showSeries = SHOW_SERIES;

            if (seriesSelectionPanel == null) {
              seriesSelectionPanel = new SeriesSelectionPanel(this::runAction);
            }

            List<GanttColumnCount> ganttColumns = getGanttColumns(dStore,
                                                                  config.getQueryInfo().getName(),
                                                                  config.getMetric().getYAxis(),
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
          series.add(config.getMetric().getYAxis().getColName());
        }
      } catch (BeginEndWrongOrderException e) {
        log.error("Error fetching distinct series", e);
      }

      setCustomFilter();
      fillSeriesFromHistoryIfNeeded(chartRange);

      chartDataLoader.setSeries(series);
      chartDataLoader.setTopMapSelected(topMapSelected);

      if (seriesType == SeriesType.CUSTOM) {
        initializeWithSeriesTable();
      } else {
        initializeGUI();
      }

      try {
        chartDataLoader.loadDataFromBdbToDeque(
            dStore.getBlockKeyTailList(config.getQueryInfo().getName(), chartRange.getBegin(), chartRange.getEnd())
        );
        chartDataLoader.loadDataFromDequeToChart(chartRange.getBegin(), chartRange.getEnd());
        chartDataLoader.setClientBegin(chartRange.getEnd() + 1);
      } catch (BeginEndWrongOrderException | SqlColMetadataException e) {
        log.catching(e);
        throw new RuntimeException(e);
      }
    } finally {
      chartDataLoader.clearBlockKeyTailsDeque();
      enablePlotUpdates();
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

      ChartRange currRange = getBeginEndRange();
      long clientBegin = chartDataLoader.getClientBegin();

      List<BlockKeyTail> tails = dStore.getBlockKeyTailList(config.getQueryInfo().getName(),
                                                            clientBegin,
                                                            currRange.getEnd());
      chartDataLoader.loadDataFromBdbToDeque(tails);
      chartDataLoader.loadDataFromDequeToChart(clientBegin, currRange.getEnd());

      if (!tails.isEmpty() || (currRange.getEnd() - clientBegin) > (chartDataLoader.getRange(config.getChartInfo(), true) * GAP)) {
        chartDataLoader.setClientBegin(currRange.getEnd() + 1);
      }
      reportRealtimeLoadSuccess();
    } catch (SeriesExceedException e) {
      throw e;
    } catch (Exception e) {
      reportRealtimeLoadError("Realtime loadData failed: table=" + config.getQueryInfo().getName()
                                  + ", mode=client, clientBegin=" + chartDataLoader.getClientBegin(), e);
    } finally {
      try {
        chartDataLoader.clearBlockKeyTailsDeque();
        enablePlotUpdates();
      } finally {
        dataUpdateLock.unlock();
      }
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

  protected void initializeWithSeriesTable() {
    this.setLayout(new BorderLayout());
    this.add(stackedChart.getChartPanel(), BorderLayout.CENTER);
    this.add(seriesSelectionPanel, BorderLayout.EAST);

    seriesSelectionPanel.setLegendVisible(seriesTableLegendVisible);

    this.revalidate();
    this.repaint();
  }

  private ChartRange getBeginEndRange() {
    long serverDateTime = System.currentTimeMillis() - config.getQueryInfo().getDeltaLocalServerTime();
    long beginRange = serverDateTime - getRangeRealTime(config.getChartInfo());
    return new ChartRange(beginRange, serverDateTime);
  }

  @Override
  protected void reloadDataForCurrentRange() {
    try {
      ChartRange currRange = getBeginEndRange();

      chartDataLoader.reset(currRange.getEnd() + 1);

      stackedChart.deleteAllSeriesData(config.getChartInfo().getRangeRealtime().getMinutes());

      chartDataLoader.loadDataFromBdbToDeque(dStore.getBlockKeyTailList(config.getQueryInfo()
                                                                            .getName(), currRange.getBegin(), currRange.getEnd()));

      chartDataLoader.loadDataFromDequeToChart(currRange.getBegin(), currRange.getEnd());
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
      ChartRange chartRange = getBeginEndRange();
      List<String> distinct = fetchDistinctSeries(chartRange);

      boolean useCustom = seriesType == SeriesType.CUSTOM || distinct.size() > THRESHOLD_SERIES;
      if (!useCustom) {
        return;
      }

      seriesType = SeriesType.CUSTOM;

      int showSeries = SHOW_SERIES;
      if (topMapSelected != null && topMapSelected.containsKey(config.getMetric().getYAxis())) {
        List<String> combined = new ArrayList<>(topMapSelected.get(config.getMetric().getYAxis()));
        for (String value : distinct) {
          if (!combined.contains(value)) {
            combined.add(value);
          }
        }
        distinct = combined;
        showSeries = topMapSelected.get(config.getMetric().getYAxis()).size();
      }

      List<GanttColumnCount> ganttColumns = getGanttColumns(dStore,
                                                            config.getQueryInfo().getName(),
                                                            config.getMetric().getYAxis(),
                                                            chartRange);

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

        chartDataLoader.setSeries(series);
        chartDataLoader.setTopMapSelected(topMapSelected);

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
          config.getQueryInfo().getName(),
          config.getMetric().getYAxis(),
          OrderBy.DESC,
          compositeFilter,
          MAX_SERIES,
          chartRange.getBegin(),
          chartRange.getEnd());
    } else {
      return dStore.getDistinct(
          config.getQueryInfo().getName(),
          config.getMetric().getYAxis(),
          OrderBy.DESC,
          null,
          MAX_SERIES,
          chartRange.getBegin(),
          chartRange.getEnd()
      );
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

    if (topMapSelected.get(config.getMetric().getYAxis()).isEmpty()) {
      topMapSelected.putIfAbsent(config.getMetric().getYAxis(), new LinkedHashSet<>(newSelection));
    } else {
      topMapSelected.get(config.getMetric().getYAxis()).clear();
      topMapSelected.get(config.getMetric().getYAxis()).addAll(newSelection);
    }

    chartDataLoader.setSeries(series);
    chartDataLoader.setTopMapSelected(topMapSelected);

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
      topMapSelected.computeIfAbsent(config.getMetric().getYAxis(), k -> new LinkedHashSet<>()).clear();
      chartDataLoader.setTopMapSelected(topMapSelected);
      dataHandler.setFilter(topMapSelected);
    }
  }

  protected void setCustomFilter() {
    if (seriesType == SeriesType.CUSTOM) {
      Set<String> newSelection = new HashSet<>(getCheckBoxSelected());

      if (topMapSelected != null) {
        topMapSelected.clear();
        topMapSelected.putIfAbsent(config.getMetric().getYAxis(), new LinkedHashSet<>(newSelection));
      } else {
        topMapSelected = new HashMap<>() {{
          put(config.getMetric().getYAxis(), new LinkedHashSet<>(newSelection));
        }};
      }

      dataHandler.setFilter(topMapSelected);
    }
  }

  private void fillSeriesFromHistoryIfNeeded(ChartRange chartRange) {
    if (!GroupFunction.COUNT.equals(config.getMetric().getGroupFunction())) {
      return;
    }

    if (seriesType != SeriesType.COMMON) {
      return;
    }

    if (!series.isEmpty()) {
      return;
    }

    try {
      long last = dStore.getLast(config.getQueryInfo().getName(), Long.MIN_VALUE, Long.MAX_VALUE);

      if (last == 0 || last == Long.MIN_VALUE) {
        return;
      }

      if (last >= chartRange.getBegin()) {
        return;
      }

      List<StackedColumn> sColumnList = dataHandler.handleFunctionComplex(last - getRangeRealTime(config.getChartInfo()), last);
      fillSeriesAnalyze(sColumnList);
      series.forEach(this::loadSeriesColorInternal);
    } catch (Exception e) {
      log.error("Error filling series from history", e);
    }
  }

}