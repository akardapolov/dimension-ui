package ru.dimension.ui.component.chart;

import java.awt.BorderLayout;
import java.awt.Color;
import java.lang.reflect.InvocationTargetException;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import jakarta.inject.Inject;
import java.awt.Component;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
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
import ru.dimension.db.model.output.StackedColumn;
import ru.dimension.di.ServiceLocator;
import ru.dimension.ui.component.chart.holder.DetailAndAnalyzeHolder;
import ru.dimension.ui.exception.NotFoundException;
import ru.dimension.ui.exception.SeriesExceedException;
import ru.dimension.ui.helper.ColorHelper;
import ru.dimension.ui.helper.ProgressBarHelper;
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

  protected SeriesSelectionPanel seriesSelectionPanel;

  protected boolean seriesTableLegendVisible = true;

  @Setter
  protected SqlQueryState sqlQueryState;
  @Setter
  protected DStore dStore;
  @Getter
  protected volatile SeriesType seriesType = SeriesType.COMMON;

  protected DetailAndAnalyzeHolder detailAndAnalyzeHolder;

  private final ColorHelper colorHelper;

  private static final AtomicInteger THREAD_SEQ = new AtomicInteger();

  protected static final String MSG_NO_SERIES =
      "<html><center>No series selected.<br>Check at least one series in the table.</center></html>";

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

  public void setSeriesTableLegendVisible(boolean legendVisible) {
    this.seriesTableLegendVisible = legendVisible;
    if (seriesSelectionPanel != null) {
      seriesSelectionPanel.setLegendVisible(legendVisible);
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

  protected void runAction(String seriesName) {
    if (executorService.isShutdown()) {
      return;
    }

    executorService.submit(this::applySeriesSelection);
  }

  protected void applySeriesSelection() {
    try {
      Set<String> target = readSelection();
      if (target.equals(new HashSet<>(series))) {
        return;
      }
      try {
        seriesSelectionPanel.setBlockRunAction(true);
        seriesSelectionPanel.getJxTable().setEnabled(false);
        onApplySelectionStart();

        if (target.isEmpty()) {
          applyEmptySelection();
          showMessage(MSG_NO_SERIES);
          return;
        }

        showProgressBar();
        while (!target.equals(new HashSet<>(series))) {
          applySelection(target);
          target = readSelection();
        }
        showChart();
      } finally {
        seriesSelectionPanel.setBlockRunAction(false);
        seriesSelectionPanel.getJxTable().setEnabled(true);
        onApplySelectionFinish();
      }
    } catch (Exception e) {
      log.error("Error applying series selection", e);
      showMessage(getErrorMessage(e));
    }
  }

  protected void applyEmptySelection() {
    clearSeriesColor();
    series.clear();
    chartDataset.clear();
    if (detailAndAnalyzeHolder != null) {
      detailAndAnalyzeHolder.detailAction().cleanMainPanel();
    }
  }

  protected void onApplySelectionStart() {
  }

  protected void onApplySelectionFinish() {
  }

  protected Set<String> readSelection() {
    return new HashSet<>(seriesSelectionPanel.getCheckBoxSelected());
  }

  protected void showProgressBar() {
    SwingUtilities.invokeLater(() -> showCenter(ProgressBarHelper.createProgressBar("Loading, please wait...")));
  }

  protected void showChart() {
    SwingUtilities.invokeLater(() -> showCenter(stackedChart.getChartPanel()));
  }

  protected void showMessage(String message) {
    SwingUtilities.invokeLater(() -> showCenter(new JLabel(message, SwingConstants.CENTER)));
  }

  private void showCenter(Component component) {
    if (!(getLayout() instanceof BorderLayout layout)) {
      return;
    }
    Component center = layout.getLayoutComponent(BorderLayout.CENTER);
    if (center != null) {
      remove(center);
    }
    add(component, BorderLayout.CENTER);
    revalidate();
    repaint();
  }

  protected String getErrorMessage(Exception e) {
    if (e instanceof SeriesExceedException) {
      return "<html><center>Too many series for a stacked chart (limit: " + THRESHOLD_SERIES
          + ").<br>Uncheck some series.</center></html>";
    }
    return "<html><center>Cannot load data for the selected series. See log for details.</center></html>";
  }

  protected abstract void applySelection(Set<String> newSelection);
}