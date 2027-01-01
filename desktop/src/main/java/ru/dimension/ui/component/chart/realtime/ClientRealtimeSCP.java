package ru.dimension.ui.component.chart.realtime;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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
    applyInitialFilter(topMapSelected);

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

            List<GanttColumnCount> ganttColumns = getGanttColumns(dStore,
                                                                  config.getQueryInfo().getName(),
                                                                  config.getMetric().getYAxis(),
                                                                  chartRange);

            List<String> preselected = getSelectedSeriesFromFilter(topMapSelected);
            List<String> selectedSeries = resolveSelectedSeries(
                distinct,
                ganttColumns,
                SHOW_SERIES,
                preselected
            );
            applyCustomSeriesFilter(selectedSeries);

            series.clear();
            series.addAll(selectedSeries);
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

      fillSeriesFromHistoryIfNeeded(chartRange);

      chartDataLoader.setSeries(series);
      chartDataLoader.setTopMapSelected(snapshotFilter());

      initializeGUI();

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

      List<String> preselected = getSelectedSeriesFromFilter(topMapSelected);

      List<GanttColumnCount> ganttColumns = getGanttColumns(dStore,
                                                            config.getQueryInfo().getName(),
                                                            config.getMetric().getYAxis(),
                                                            chartRange);

      List<String> selectedSeries = resolveSelectedSeries(
          distinct,
          ganttColumns,
          SHOW_SERIES,
          preselected
      );

      runOnEdt(() -> {
        series.clear();
        series.addAll(selectedSeries);
        applyCustomSeriesFilter(selectedSeries);

        chartDataLoader.setSeries(series);
        chartDataLoader.setTopMapSelected(snapshotFilter());

        initializeGUI();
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