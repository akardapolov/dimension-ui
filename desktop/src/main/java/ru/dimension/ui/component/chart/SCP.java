package ru.dimension.ui.component.chart;

import java.awt.BorderLayout;
import java.awt.Color;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import jakarta.inject.Inject;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.plot.PlotOrientation;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.output.GanttColumnCount;
import ru.dimension.db.model.output.StackedColumn;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.di.ServiceLocator;
import ru.dimension.ui.component.chart.holder.DetailAndAnalyzeHolder;
import ru.dimension.ui.exception.NotFoundException;
import ru.dimension.ui.helper.ColorHelper;
import ru.dimension.ui.laf.LaF;
import ru.dimension.ui.laf.LafColorGroup;
import ru.dimension.ui.manager.ConfigurationManager;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.config.ChartUISettings;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.config.UISettings;
import ru.dimension.ui.model.data.CategoryTableXYDatasetRealTime;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.view.SeriesType;
import ru.dimension.ui.state.SqlQueryState;

@Log4j2
public abstract class SCP extends JPanel implements HelperChart, DetailChart {

  @Getter
  protected final ChartConfig config;

  protected final CategoryTableXYDatasetRealTime chartDataset;
  protected final ProfileTaskQueryKey profileTaskQueryKey;

  protected StackedChart stackedChart;
  private JFreeChart jFreeChart;

  private ChartUISettings chartUISettings;

  protected Set<String> series;

  protected Map<CProfile, LinkedHashSet<String>> topMapSelected;
  protected FunctionDataHandler dataHandler;
  @Setter
  private Consumer<Map<CProfile, LinkedHashSet<String>>> filterSyncListener;

  @Setter
  protected SqlQueryState sqlQueryState;
  @Setter
  protected DStore dStore;
  @Getter
  protected volatile SeriesType seriesType = SeriesType.COMMON;

  protected DetailAndAnalyzeHolder detailAndAnalyzeHolder;

  private final ColorHelper colorHelper;

  private static final AtomicInteger THREAD_SEQ = new AtomicInteger();

  protected final ExecutorService executorService = createSeriesExecutor();

  private static ExecutorService createSeriesExecutor() {
    ThreadPoolExecutor executor = new ThreadPoolExecutor(
        1, 1, 30, TimeUnit.SECONDS,
        new LinkedBlockingQueue<>(),
        r -> {
          Thread t = new Thread(r, "scp-series-" + THREAD_SEQ.incrementAndGet());
          t.setDaemon(true);
          return t;
        });
    executor.allowCoreThreadTimeOut(true);
    return executor;
  }

  public void dispose() {
    executorService.shutdownNow();
  }

  public SCP(ChartConfig config,
             ProfileTaskQueryKey profileTaskQueryKey) {
    this.config = config;
    this.profileTaskQueryKey = profileTaskQueryKey;
    this.chartDataset = new CategoryTableXYDatasetRealTime();

    if (config.getMetric().getYAxis().getCsType() == null) {
      throw new NotFoundException("Column storage type undefined: " + config.getMetric().getYAxis());
    }

    this.series = Collections.synchronizedSet(new LinkedHashSet<>());

    this.colorHelper = ServiceLocator.get(ColorHelper.class);

    createStackedChart(colorHelper);
    createColor(colorHelper);
  }

  protected void createStackedChart(ColorHelper colorHelper) {
    this.stackedChart = new StackedChart(getChartPanel(this.chartDataset), colorHelper);
    this.stackedChart.setLegendFontSize(config.getLegendFontSize());
    this.stackedChart.setSelectionWheelEnabled(config.isSelectionWheelEnabled());
    this.stackedChart.setSelectionEnabled(config.isSelectionEnabled());

    this.chartUISettings = loadChartUISettings();
    this.stackedChart.setLegendFixedWidth(this.chartUISettings.getLegendFixedWidth());
    this.stackedChart.setLegendFixedSize(this.chartUISettings.isLegendFixedSize());
    this.stackedChart.applyAxisSettings(this.chartUISettings);

    this.stackedChart.initialize();

    LaF.setBackgroundAndTextColorForStackedChartPanel(LafColorGroup.CHART_PANEL, this.stackedChart);
  }

  private ChartUISettings loadChartUISettings() {
    try {
      List<UISettings> settingsList = ServiceLocator.get(ConfigurationManager.class).getConfigList(UISettings.class);
      if (!settingsList.isEmpty() && settingsList.get(0).getChartSettings() != null) {
        return settingsList.get(0).getChartSettings();
      }
    } catch (Exception e) {
      log.warn("Could not load UI settings for chart, defaults will be used", e);
    }
    return new ChartUISettings();
  }

  protected void createColor(ColorHelper colorHelper) {
    GroupFunction groupFunction = config.getMetric().getGroupFunction();
    if (groupFunction == GroupFunction.SUM || groupFunction == GroupFunction.AVG) {
      String columnName = config.getMetric().getYAxis().getColName();
      Color color = colorHelper.getColor(profileTaskQueryKey.getColorProfileName(), columnName);

      loadSeriesColorExternal(Map.of(columnName, color));
      loadSeriesColorInternal(columnName);
    }
  }

  protected ChartPanel getChartPanel(CategoryTableXYDatasetRealTime dataset) {
    DateAxis dateAxis = new DateAxis();
    jFreeChart = ChartFactory.createStackedXYAreaChart(config.getTitle(),
                                                       config.getXAxisLabel(),
                                                       config.getYAxisLabel(),
                                                       dataset,
                                                       PlotOrientation.VERTICAL,
                                                       dateAxis,
                                                       config.isLegend(),
                                                       config.isTooltips(),
                                                       config.isUrls());

    return new ChartPanel(jFreeChart, true, true, true, false, true);
  }

  public abstract void initialize();

  public abstract void loadData();

  public void reloadData() {
  }

  public void loadSeriesColor(Metric metric, Map<String, Color> seriesColorMap) {
    if (GroupFunction.COUNT.equals(metric.getGroupFunction())) {
      log.info("Try to load series color from the main chart");

      if (seriesColorMap == null || seriesColorMap.isEmpty()) {
        log.info("Empty series color map");
      } else {
        loadSeriesColorExternal(seriesColorMap);
      }
    }
  }

  public void loadSeriesColorExternal(Map<String, Color> seriesColorMap) {
    seriesColorMap.forEach((seriesName, color) -> this.stackedChart.loadExternalSeriesColor(seriesName, color));
  }

  public void loadSeriesColorInternal(String seriesName) {
    this.stackedChart.loadSeriesColorInternal(profileTaskQueryKey.getColorProfileName(), seriesName);
  }

  public void refreshSeriesColors() {
    this.stackedChart.refreshSeriesColors(profileTaskQueryKey.getColorProfileName());
  }

  public void pinSeriesHighlight(String seriesKey) {
    if (seriesKey == null || seriesKey.isEmpty()) {
      this.stackedChart.unpinSeries();
    } else {
      this.stackedChart.pinSeries(seriesKey);
    }
  }

  public void unpinSeriesHighlight() {
    this.stackedChart.unpinSeries();
  }

  protected void initializeGUI() {
    this.setLayout(new BorderLayout());
    this.add(stackedChart.getChartPanel(), BorderLayout.CENTER);
  }

  protected void initializeDateAxis(long begin, long end) {
    this.stackedChart.setDateAxis(begin, end);
  }

  public Map<String, Color> getSeriesColorMap() {
    return stackedChart.getSeriesColorMap();
  }

  public Map<CProfile, LinkedHashSet<String>> getFilter() {
    return topMapSelected;
  }

  public Map<CProfile, LinkedHashSet<String>> getTopMapSelected() {
    return topMapSelected;
  }

  protected void applyInitialFilter(Map<CProfile, LinkedHashSet<String>> initialFilter) {
    Map<CProfile, LinkedHashSet<String>> normalized = copyFilterMap(initialFilter);
    if (isFilterEmpty(normalized)) {
      this.topMapSelected = null;
      setDataHandlerFilter(null);
    } else {
      this.topMapSelected = normalized;
      setDataHandlerFilter(normalized);
    }
  }

  protected void applyCustomSeriesFilter(Collection<String> selectedSeries) {
    if (topMapSelected == null) {
      topMapSelected = new HashMap<>();
    }
    LinkedHashSet<String> selected = selectedSeries == null
        ? new LinkedHashSet<>()
        : new LinkedHashSet<>(selectedSeries);
    topMapSelected.put(config.getMetric().getYAxis(), selected);
    setDataHandlerFilter(topMapSelected);
    notifyFilterSync();
  }

  protected void setDataHandlerFilter(Map<CProfile, LinkedHashSet<String>> filter) {
    if (dataHandler != null) {
      dataHandler.setFilter(isFilterEmpty(filter) ? null : copyFilterMap(filter));
    }
  }

  protected Map<CProfile, LinkedHashSet<String>> snapshotFilter() {
    return isFilterEmpty(topMapSelected) ? null : copyFilterMap(topMapSelected);
  }

  private void notifyFilterSync() {
    Consumer<Map<CProfile, LinkedHashSet<String>>> listener = filterSyncListener;
    if (listener == null) {
      return;
    }
    Map<CProfile, LinkedHashSet<String>> snapshot = snapshotFilter();
    SwingUtilities.invokeLater(() -> listener.accept(snapshot));
  }

  protected static Map<CProfile, LinkedHashSet<String>> copyFilterMap(
      Map<CProfile, LinkedHashSet<String>> source) {
    Map<CProfile, LinkedHashSet<String>> copy = new HashMap<>();
    if (source != null) {
      source.forEach((profile, values) -> copy.put(
          profile,
          values == null ? new LinkedHashSet<>() : new LinkedHashSet<>(values)
      ));
    }
    return copy;
  }

  protected static boolean isFilterEmpty(Map<CProfile, LinkedHashSet<String>> filter) {
    return filter == null
        || filter.isEmpty()
        || filter.values().stream().allMatch(values -> values == null || values.isEmpty());
  }

  protected List<String> getSelectedSeriesFromFilter(
      Map<CProfile, LinkedHashSet<String>> filterMap) {
    if (filterMap == null) {
      return List.of();
    }
    LinkedHashSet<String> selected = filterMap.get(config.getMetric().getYAxis());
    if (selected == null || selected.isEmpty()) {
      return List.of();
    }
    return new ArrayList<>(selected);
  }

  protected List<String> resolveSelectedSeries(List<String> distinct,
                                               List<GanttColumnCount> ganttColumns,
                                               int showSeries,
                                               Collection<String> preselected) {
    return new ArrayList<>(SeriesSelectionModel.resolveSelectedSeries(
        distinct,
        ganttColumns,
        showSeries,
        preselected
    ));
  }

  public CategoryTableXYDatasetRealTime getChartDataset() {
    return chartDataset;
  }

  protected void fillSeriesAnalyze(List<StackedColumn> sColumnList) {
    if (GroupFunction.COUNT.equals(config.getMetric().getGroupFunction())) {
      sColumnList.stream()
          .map(StackedColumn::getKeyCount)
          .map(Map::keySet)
          .flatMap(Collection::stream)
          .forEach(series::add);
    } else if (GroupFunction.SUM.equals(config.getMetric().getGroupFunction())) {
      sColumnList.stream()
          .map(StackedColumn::getKeySum)
          .map(Map::keySet)
          .flatMap(Collection::stream)
          .forEach(series::add);
    } else if (GroupFunction.AVG.equals(config.getMetric().getGroupFunction())) {
      sColumnList.stream()
          .map(StackedColumn::getKeyAvg)
          .map(Map::keySet)
          .flatMap(Collection::stream)
          .forEach(series::add);
    } else {
      sColumnList.stream()
          .map(StackedColumn::getKeyCount)
          .map(Map::keySet)
          .flatMap(Collection::stream)
          .forEach(series::add);
    }
  }

  public boolean hasNonEmptyKeyCount(List<StackedColumn> sColumnList) {
    return sColumnList.stream()
        .anyMatch(sColumn -> sColumn != null &&
            sColumn.getKeyCount() != null &&
            !sColumn.getKeyCount().isEmpty());
  }

  public JFreeChart getjFreeChart() {
    return jFreeChart;
  }

  public ChartPanel getSwingChartPanel() {
    return stackedChart != null ? stackedChart.getChartPanel() : null;
  }

  public void clearSelectionRegion() {
    stackedChart.clearSelectionRegion();
  }

  public void snapshotSelectionRegion() {
    if (this.stackedChart != null) {
      this.stackedChart.snapshotSelectionRegion();
    }
  }

  public void restoreSelectionRegion() {
    if (this.stackedChart != null) {
      this.stackedChart.restoreSelectionRegion();
    }
  }

  public void restoreSelectionRegionAfterNextDraw() {
    if (this.stackedChart != null) {
      this.stackedChart.restoreSelectionRegionAfterNextDraw();
    }
  }

  public void setChartUISettings(ChartUISettings chartUISettings) {
    this.chartUISettings = chartUISettings;
    applyChartUISettings();
  }

  public void refreshAxisSettings() {
    this.chartUISettings = loadChartUISettings();
    applyChartUISettings();
  }

  private void applyChartUISettings() {
    if (this.stackedChart == null || this.chartUISettings == null) {
      return;
    }
    this.stackedChart.setLegendFixedWidth(this.chartUISettings.getLegendFixedWidth());
    this.stackedChart.setLegendFixedSize(this.chartUISettings.isLegendFixedSize());
    this.stackedChart.applyAxisSettings(this.chartUISettings);
  }

  public void setLegendTitleVisible(boolean visible) {
    if (this.stackedChart != null) {
      this.stackedChart.setLegendTitleVisible(visible, chartUISettings);
    }
  }

  public void setRangeAxisVisible(boolean visible) {
    if (this.stackedChart != null) {
      this.stackedChart.setRangeAxisVisible(visible);
    }
  }

  public void setMouseWheelEnabled(boolean enabled) {
    if (this.stackedChart != null) {
      this.stackedChart.setMouseWheelEnabled(enabled);
    }
  }

  public void setChartTitle(String titleText) {
    this.stackedChart.setChartTitle(titleText);
  }

  protected void disablePlotUpdates() {
    stackedChart.setNotifyPlot(false);
  }

  protected void enablePlotUpdates() {
    stackedChart.setNotifyPlot(true);
  }

  protected void runOnEdt(Runnable runnable) {
    if (SwingUtilities.isEventDispatchThread()) {
      runnable.run();
      return;
    }

    try {
      SwingUtilities.invokeAndWait(runnable);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RuntimeException(e);
    } catch (InvocationTargetException e) {
      Throwable cause = e.getCause();

      if (cause instanceof RuntimeException runtimeException) {
        throw runtimeException;
      }
      if (cause instanceof Error error) {
        throw error;
      }
      throw new RuntimeException(cause);
    }
  }

  public void clearSeriesColor() {
    this.stackedChart.clearSeriesColor();
  }

  public void setHolderDetailsAndAnalyze(DetailAndAnalyzeHolder detailAndAnalyzeHolder) {
    this.detailAndAnalyzeHolder = detailAndAnalyzeHolder;
  }

  public void setOnSelectionAttempt(Runnable selectionAttemptHandler) {
    if (this.stackedChart != null) {
      this.stackedChart.setSelectionAttemptHandler(selectionAttemptHandler);
    }
  }

}
