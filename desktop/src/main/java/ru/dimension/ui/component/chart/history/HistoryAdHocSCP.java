package ru.dimension.ui.component.chart.history;

import java.awt.BorderLayout;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.Getter;
import lombok.extern.log4j.Log4j2;
import org.jfree.chart.util.IDetailPanel;
import ru.dimension.db.core.DStore;
import ru.dimension.db.exception.BeginEndWrongOrderException;
import ru.dimension.db.exception.GanttColumnNotSupportedException;
import ru.dimension.db.exception.SqlColMetadataException;
import ru.dimension.db.model.output.GanttColumnCount;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.component.chart.ChartConfig;
import ru.dimension.ui.component.chart.FunctionDataHandler;
import ru.dimension.ui.component.chart.HelperChart;
import ru.dimension.ui.component.chart.SCP;
import ru.dimension.ui.component.chart.SeriesSelectionPanel;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.chart.ChartRange;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.view.SeriesType;

@Log4j2
public class HistoryAdHocSCP extends SCP {

  protected FunctionDataHandler dataHandler;
  @Getter
  protected Map<CProfile, LinkedHashSet<String>> topMapSelected;

  public HistoryAdHocSCP(DStore dStore,
                         ChartConfig config,
                         ProfileTaskQueryKey profileTaskQueryKey,
                         Map<CProfile, LinkedHashSet<String>> topMapSelected) {
    super(config, profileTaskQueryKey);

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
  }

  @Override
  public void initialize() {
    dStore.syncBackendDb();

    ChartRange chartRange = getChartRangeExact(config.getChartInfo());

    try {
      if (GroupFunction.COUNT.equals(config.getMetric().getGroupFunction())) {
        List<String> distinct = getDistinct(dStore,
                                            config.getQueryInfo().getName(),
                                            config.getMetric().getYAxis(),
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
                                                                config.getQueryInfo().getName(),
                                                                config.getMetric().getYAxis(),
                                                                chartRange);

          seriesSelectionPanel.initializeTable(distinct, ganttColumns, showSeries);

          List<String> checkBoxSelected = seriesSelectionPanel.getCheckBoxSelected();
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

    loadDataHistoryCommon(chartRange);

    initializeDateAxis(chartRange.getBegin(), chartRange.getEnd());

    if (SeriesType.CUSTOM.equals(seriesType)) {
      initializeWithSeriesTable();
    } else {
      initializeGUI();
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

  private void initializeWithSeriesTable() {
    this.setLayout(new BorderLayout());
    this.add(stackedChart.getChartPanel(), BorderLayout.CENTER);
    this.add(seriesSelectionPanel, BorderLayout.EAST);

    seriesSelectionPanel.setLegendVisible(seriesTableLegendVisible);

    this.revalidate();
    this.repaint();
  }

  protected void applySelection(Set<String> newSelection) {
    clearSeriesColor();
    series.clear();
    series.addAll(newSelection);

    if (topMapSelected == null) {
      topMapSelected = new HashMap<>();
      dataHandler.setFilter(topMapSelected);
    }
    LinkedHashSet<String> selected =
        topMapSelected.computeIfAbsent(config.getMetric().getYAxis(), k -> new LinkedHashSet<>());
    selected.clear();
    selected.addAll(newSelection);

    ChartRange chartRange = getChartRangeExact(config.getChartInfo());

    if (detailAndAnalyzeHolder != null) {
      detailAndAnalyzeHolder.detailAction().cleanMainPanel();
    }

    loadDataHistoryCommon(chartRange);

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
      dataHandler.setFilter(topMapSelected);
    }
  }

  private void loadDataHistoryCommon(ChartRange chartRange) {
    chartDataset.clear();
    Set<String> filteredSeries = new HashSet<>(series);

    if (Objects.isNull(seriesType) || SeriesType.COMMON.equals(seriesType)) {
      dataHandler.fillSeriesData(chartRange.getBegin(), chartRange.getEnd(), filteredSeries);
    }

    boolean applyFilter = topMapSelected != null
        && !topMapSelected.isEmpty()
        && topMapSelected.values().stream().anyMatch(set -> !set.isEmpty());

    double range = HelperChart.calculateRange(config.getMetric(), chartRange, config.getMaxPointsPerGraph());

    double k = HelperChart.calculateK(range, config.getMetric().getNormFunction());

    for (long dtBegin = chartRange.getBegin(); dtBegin <= chartRange.getEnd(); dtBegin += Math.round(range)) {
      long dtEnd = dtBegin + Math.round(range) - 1;
      if (applyFilter) {
        dataHandler.handleFunction(dtBegin, dtEnd, k, filteredSeries, topMapSelected, stackedChart);
      } else {
        dataHandler.handleFunction(dtBegin, dtEnd, false, dtBegin, k, filteredSeries, stackedChart);
      }
    }
  }

  @Override
  public void loadData() {
  }

  @Override
  public void addChartListenerReleaseMouse(IDetailPanel iDetailPanel) {
    stackedChart.addChartListenerReleaseMouse(iDetailPanel);
  }

  @Override
  public void removeChartListenerReleaseMouse(IDetailPanel iDetailPanel) {
    stackedChart.removeChartListenerReleaseMouse(iDetailPanel);
  }
}