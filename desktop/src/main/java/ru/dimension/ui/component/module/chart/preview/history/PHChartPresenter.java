package ru.dimension.ui.component.module.chart.preview.history;

import static ru.dimension.ui.helper.ProgressBarHelper.createProgressBar;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.util.Collections;
import java.util.WeakHashMap;
import java.util.Set;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Date;
import javax.swing.SwingUtilities;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.model.profile.cstype.CType;
import ru.dimension.di.ServiceLocator;
import ru.dimension.ui.component.broker.Destination;
import ru.dimension.ui.component.broker.Message;
import ru.dimension.ui.component.broker.MessageBroker;
import ru.dimension.ui.component.broker.MessageBroker.Block;
import ru.dimension.ui.component.broker.MessageBroker.Panel;
import ru.dimension.ui.component.chart.ChartConfig;
import ru.dimension.ui.component.chart.HelperChart;
import ru.dimension.ui.component.chart.SCP;
import ru.dimension.ui.component.chart.history.HistorySCP;
import ru.dimension.ui.component.model.ChartConfigState;
import ru.dimension.ui.component.model.ChartLegendState;
import ru.dimension.ui.component.module.base.BaseUnitPresenter;
import ru.dimension.ui.component.module.chart.ChartModule;
import ru.dimension.ui.component.module.chart.dialog.ChartDetailDialog;
import ru.dimension.ui.component.module.chart.preview.DetailChartContext;
import ru.dimension.ui.component.panel.LegendPanel;
import ru.dimension.ui.helper.KeyHelper;
import ru.dimension.ui.helper.SwingTaskRunner;
import ru.dimension.ui.manager.ProfileManager;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.chart.ChartRange;
import ru.dimension.ui.model.chart.ChartType;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.function.NormFunction;
import ru.dimension.ui.model.function.TimeRangeFunction;
import ru.dimension.ui.model.info.gui.ChartInfo;
import ru.dimension.ui.model.view.RangeHistory;
import ru.dimension.ui.router.event.EventDispatcher;
import ru.dimension.ui.router.listener.CollectStartStopListener;
import ru.dimension.ui.state.ChartKey;
import ru.dimension.ui.state.UIState;

@Log4j2
public class PHChartPresenter extends BaseUnitPresenter<PHChartView> implements HelperChart {

  private final DetailChartContext detailContext;
  private final boolean shortMode;

  private boolean breakdownSettingsVisible = false;

  private final Set<Component> attachedComponents =
      Collections.newSetFromMap(new WeakHashMap<>());

  private final MouseAdapter chartMouseListener = new MouseAdapter() {
    @Override
    public void mousePressed(MouseEvent e) {
      if (SwingUtilities.isLeftMouseButton(e)) {
        openDetail();
      } else if (e.isPopupTrigger()) {
        showChartSettingsPopup(e);
      }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
      if (e.isPopupTrigger()) {
        showChartSettingsPopup(e);
      }
    }
  };

  @Setter
  private Consumer<ChartDetailDialog> detailDialogConsumer;

  public PHChartPresenter(MessageBroker.Component component,
                           PHChartModel model,
                           PHChartView view,
                           ExecutorService executor,
                           DetailChartContext detailContext) {
    super(component, model, view, executor);
    this.detailContext = detailContext;
    this.shortMode = view.isShortMode();
  }

  @Override
  public void initializePresenter() {
    initializeFromState();
    setupHandlers();
    initializeFilterPanel();
  }

  @Override
  public void initializeCharts() {
    updateChartInternal(detailContext.seriesColorMap(), detailContext.topMapSelected());
  }

  @Override
  public void updateChart() {
    updateChartInternal(detailContext.seriesColorMap(), detailContext.topMapSelected());
  }

  @Override
  protected LegendPanel getLegendPanel() {
    return view.getHistoryLegendPanel();
  }

  @Override
  protected Panel getPanelType() {
    return Panel.HISTORY;
  }

  @Override
  protected void updateChartInternal(Map<String, Color> seriesColorMap,
                                     Map<CProfile, LinkedHashSet<String>> topMapSelected) {
    SwingTaskRunner.runWithProgress(
        view.getChartPanel(),
        executor,
        () -> {
          clearChartPanel();
          disposeChart();

          chart = createChartInstance(topMapSelected);
          attachFilterSync(view.getHistoryFilterPanel());

          if (seriesColorMap != null && !seriesColorMap.isEmpty()) {
            chart.loadSeriesColor(metric, seriesColorMap);
          }

          chart.initialize();

          handleLegendChange(UIState.INSTANCE.getShowLegend(model.getChartKey()));

          ChartRange chartRange = getChartRange(chart.getConfig().getChartInfo());
          view.getHistoryFilterPanel()
              .setDataSource(model.getDStore(), metric, chartRange.getBegin(), chartRange.getEnd());

          if (seriesColorMap == null) {
            view.getHistoryFilterPanel().clearFilterPanel();
          }
          view.getHistoryFilterPanel().setSeriesColorMap(chart.getSeriesColorMap());
          view.getHistoryFilterPanel().getMetric().setGroupFunction(chart.getConfig().getMetric().getGroupFunction());

          return () -> {
            addChartToPanel(chart);
    if (shortMode && chart != null) {
      attachShortModeInteractions(chart);
    }
            view.getHistoryFilterPanel().setEnabled(true);
          };
        },
        e -> log.error("Error updating history preview chart", e),
        () -> createProgressBar("Updating history preview chart...")
    );
  }

  private void initializeFromState() {
    ChartKey chartKey = model.getChartKey();

    if (CType.STRING.equals(model.getMetric().getYAxis().getCsType().getCType())) {
      view.getHistoryFunctionPanel().setEnabled(true, false, false);
    } else {
      view.getHistoryFunctionPanel().setEnabled(true, true, true);
    }
    GroupFunction groupFunction = UIState.INSTANCE.getHistoryGroupFunction(chartKey);
    if (groupFunction != null) {
      metric.setGroupFunction(groupFunction);
    }
    view.getHistoryFunctionPanel().setSelected(metric.getGroupFunction());

    RangeHistory modelRange = model.getChartInfo().getRangeHistory();
    view.getHistoryRangePanel().setSelectedRange(modelRange);

    if (RangeHistory.CUSTOM.equals(modelRange)) {
      ChartRange customRange = new ChartRange(model.getChartInfo().getCustomBegin(),
                                              model.getChartInfo().getCustomEnd());
      view.getHistoryRangePanel().getDateTimePickerFrom().setDate(new Date(customRange.getBegin()));
      view.getHistoryRangePanel().getDateTimePickerTo().setDate(new Date(customRange.getEnd()));
    }

    Boolean showLegend = UIState.INSTANCE.getShowLegend(chartKey,
                                                        component.name(),
                                                        ChartLegendState.SHOW);
    view.getHistoryLegendPanel().setSelected(showLegend);

    TimeRangeFunction timeRangeFunction = UIState.INSTANCE.getTimeRangeFunction(chartKey);
    if (timeRangeFunction != null) {
      metric.setTimeRangeFunction(timeRangeFunction);
    }
    view.getHistoryTimeRangeFunctionPanel().setSelected(metric.getTimeRangeFunction());

    NormFunction normFunction = UIState.INSTANCE.getNormFunction(chartKey);
    if (normFunction != null) {
      metric.setNormFunction(normFunction);
    }
    view.getHistoryNormFunctionPanel().setSelected(metric.getNormFunction());
  }

  private void setupHandlers() {
    view.getHistoryFunctionPanel().setRunAction(this::handleGroupFunctionChange);
    view.getHistoryRangePanel().setRunAction(this::handleHistoryRangeChange);
    view.getHistoryTimeRangeFunctionPanel().setRunAction(this::handleTimeRangeFunctionChange);
    view.getHistoryNormFunctionPanel().setRunAction(this::handleNormFunctionChange);

    view.getHistoryLegendPanel().setStateChangeConsumer(
        show -> handleLegendChange(ChartLegendState.SHOW.equals(show))
    );

    view.getHistoryRangePanel().getButtonApplyRange().addActionListener(e -> applyCustomRange());

    view.setDetailsButtonAction(e -> handleDetailsButton());
  }

  private void initializeFilterPanel() {
    view.getHistoryFilterPanel().initializeChartPanel(model.getChartKey(), model.getTableInfo(), Panel.HISTORY);
  }

  private SCP createChartInstance(Map<CProfile, LinkedHashSet<String>> topMapSelected) {
    ChartConfig config = buildChartConfig();

    ChartRange chartRange = getChartRange(config.getChartInfo());
    config.getChartInfo().setCustomBegin(chartRange.getBegin());
    config.getChartInfo().setCustomEnd(chartRange.getEnd());

    ProfileTaskQueryKey key = model.getKey();
    DStore dStore = model.getDStore();

    SCP chartInstance = bindSelectionHint(new HistorySCP(dStore, config, key, topMapSelected, true));

    if (shortMode) {
      attachShortModeInteractions(chartInstance);
    }

    return chartInstance;
  }

  private void attachShortModeInteractions(SCP chartInstance) {
    attachMouseListenerDeep(chartInstance);

    org.jfree.chart.ChartPanel chartPanel = chartInstance.getSwingChartPanel();
    if (chartPanel != null) {
      chartPanel.setPopupMenu(null);
      attachMouseListenerDeep(chartPanel);
    }
  }

  public void attachShortModeInteractions(javax.swing.JComponent card) {
    if (!shortMode) {
      return;
    }

    attachMouseListenerDeep(card);
  }

  private void attachMouseListenerDeep(Component component) {
    if (!attachedComponents.add(component)) {
      return;
    }
    component.addMouseListener(chartMouseListener);
    if (component instanceof Container container) {
      for (Component child : container.getComponents()) {
        attachMouseListenerDeep(child);
      }
    }
  }

  private void showChartSettingsPopup(MouseEvent e) {
    toggleBreakdownSettings();
  }

  private void toggleBreakdownSettings() {
    setBreakdownSettingsVisible(!breakdownSettingsVisible);
  }

  private void setBreakdownSettingsVisible(boolean visible) {
    breakdownSettingsVisible = visible;

    if (visible) {
      view.showSettingsDialog(view.getChartPanel());
    } else {
      view.hideSettingsDialog();
    }
  }

  public void openDetail() {
    try {
      handleDetailsButton();
    } catch (Exception e) {
      log.error("Failed to open chart details dialog for {}", model.getChartKey(), e);
    }
  }

  private SCP bindSelectionHint(SCP chartInstance) {
    chartInstance.setOnSelectionAttempt(this::handleSelectionAttempt);
    return chartInstance;
  }

  private void handleSelectionAttempt() {
    javax.swing.SwingUtilities.invokeLater(() -> view.highlightDetailsButton());
  }

  private ChartConfig buildChartConfig() {
    ChartConfig config = new ChartConfig();

    ChartKey chartKey = new ChartKey(model.getKey(), model.getMetric().getYAxis());
    Metric metricCopy = metric.copy();
    ChartInfo chartInfoCopy = model.getChartInfo().copy();

    GroupFunction groupFunction = UIState.INSTANCE.getHistoryGroupFunction(chartKey);
    if (groupFunction != null) {
      metricCopy.setGroupFunction(groupFunction);
      metricCopy.setChartType(GroupFunction.COUNT.equals(groupFunction) ? ChartType.STACKED : ChartType.LINEAR);
    }

    RangeHistory localRange = UIState.INSTANCE.getHistoryRange(chartKey,
                                                               component.name(),
                                                               RangeHistory.DAY);
    RangeHistory modelRange = chartInfoCopy.getRangeHistory();
    RangeHistory effective = modelRange != null ? modelRange : localRange;
    chartInfoCopy.setRangeHistory(effective);

    if (RangeHistory.CUSTOM.equals(effective)) {
      ChartRange customRange = UIState.INSTANCE.getHistoryCustomRange(chartKey);
      if (RangeHistory.CUSTOM.equals(modelRange)) {
        customRange = new ChartRange(model.getChartInfo().getCustomBegin(),
                                     model.getChartInfo().getCustomEnd());
      }
      if (customRange != null) {
        chartInfoCopy.setCustomBegin(customRange.getBegin());
        chartInfoCopy.setCustomEnd(customRange.getEnd());
      }
    }

    TimeRangeFunction timeRangeFunction = UIState.INSTANCE.getTimeRangeFunction(chartKey);
    if (timeRangeFunction != null) {
      metricCopy.setTimeRangeFunction(timeRangeFunction);
    }
    NormFunction normFunction = UIState.INSTANCE.getNormFunction(chartKey);
    if (normFunction != null) {
      metricCopy.setNormFunction(normFunction);
    }

    config.setChartKey(chartKey);
    config.setTitle("");
    config.setXAxisLabel(model.getMetric().getYAxis().getColName());
    config.setYAxisLabel("Value");
    config.setMetric(metricCopy);
    config.setChartInfo(chartInfoCopy);
    config.setQueryInfo(model.getQueryInfo());
    config.setSelectionWheelEnabled(false);
    config.setSelectionEnabled(false);

    return config;
  }

  public void handleGroupFunctionChange(String action,
                                        GroupFunction function) {
    metric.setGroupFunction(function);
    metric.setChartType(GroupFunction.COUNT.equals(function) ? ChartType.STACKED : ChartType.LINEAR);
    UIState.INSTANCE.putHistoryGroupFunction(model.getChartKey(), function);
    view.getHistoryFilterPanel().clearFilterPanel();
    updateChart();
  }

  public void handleHistoryRangeChangeUI(RangeHistory range) {
    UIState.INSTANCE.putHistoryRange(model.getChartKey(), range);
    model.getChartInfo().setRangeHistory(range);
    view.getHistoryRangePanel().setSelectedRange(range);
  }

  public void handleHistoryRangeChange(String action,
                                       RangeHistory range) {
    handleHistoryRangeChangeUI(range);
    updateChart();
  }

  private void handleTimeRangeFunctionChange(String action,
                                             TimeRangeFunction function) {
    UIState.INSTANCE.putTimeRangeFunction(model.getChartKey(), function);
    metric.setTimeRangeFunction(function);
    updateChart();
  }

  private void handleNormFunctionChange(String action,
                                        NormFunction function) {
    UIState.INSTANCE.putNormFunction(model.getChartKey(), function);
    metric.setNormFunction(function);
    updateChart();
  }

  private void applyCustomRange() {
    var rangePanel = view.getHistoryRangePanel();

    rangePanel.getButtonGroup().clearSelection();
    rangePanel.getCustom().setSelected(true);
    rangePanel.colorButton(RangeHistory.CUSTOM);

    Date from = rangePanel.getDateTimePickerFrom().getDate();
    Date to = rangePanel.getDateTimePickerTo().getDate();
    ChartRange chartRange = new ChartRange(from.getTime(), to.getTime());

    UIState.INSTANCE.putHistoryCustomRange(model.getChartKey(), chartRange);

    handleHistoryRangeChange("rangeChanged", RangeHistory.CUSTOM);
  }

  public void handleHistoryCustomRange(ChartRange range) {
    UIState.INSTANCE.putHistoryCustomRange(model.getChartKey(), range);
    UIState.INSTANCE.putHistoryRange(model.getChartKey(), RangeHistory.CUSTOM);
    model.getChartInfo().setRangeHistory(RangeHistory.CUSTOM);
    model.getChartInfo().setCustomBegin(range.getBegin());
    model.getChartInfo().setCustomEnd(range.getEnd());

    view.getHistoryRangePanel().setSelectedRange(RangeHistory.CUSTOM);
    view.getHistoryRangePanel().getDateTimePickerFrom().setDate(new java.util.Date(range.getBegin()));
    view.getHistoryRangePanel().getDateTimePickerTo().setDate(new java.util.Date(range.getEnd()));

    updateChart();
  }

  public void refreshChartData(ChartRange range) {
    model.getChartInfo().setRangeHistory(RangeHistory.CUSTOM);
    model.getChartInfo().setCustomBegin(range.getBegin());
    model.getChartInfo().setCustomEnd(range.getEnd());

    SCP current = chart;
    if (current == null) {
      updateChart();
      return;
    }

    current.getConfig().getChartInfo().setRangeHistory(RangeHistory.CUSTOM);
    current.getConfig().getChartInfo().setCustomBegin(range.getBegin());
    current.getConfig().getChartInfo().setCustomEnd(range.getEnd());

    executor.execute(() -> {
      try {
        current.reloadData();
        view.getHistoryFilterPanel().setDataSource(model.getDStore(), metric, range.getBegin(), range.getEnd());
        view.getHistoryFilterPanel().setSeriesColorMap(current.getSeriesColorMap());
        view.getHistoryFilterPanel().getMetric().setGroupFunction(current.getConfig().getMetric().getGroupFunction());
        SwingUtilities.invokeLater(() -> {
          view.getHistoryFilterPanel().setEnabled(true);
          view.getChartPanel().revalidate();
          view.getChartPanel().repaint();
        });
      } catch (Exception e) {
        log.error("Error refreshing history preview chart data for {}", model.getChartKey(), e);
      }
    });
  }

  private void sendShowChartFullMessage() {
    MessageBroker broker = MessageBroker.getInstance();
    Message message = Message.builder()
        .destination(Destination.builder()
                         .component(component)
                         .module(MessageBroker.Module.CHARTS)
                         .panel(Panel.NONE)
                         .block(Block.NONE)
                         .build())
        .action(MessageBroker.Action.SHOW_CHART_FULL)
        .parameter("chartKey", model.getChartKey())
        .parameter("key", model.getKey())
        .parameter("metric", metric)
        .parameter("queryInfo", model.getQueryInfo())
        .parameter("chartInfo", model.getChartInfo())
        .parameter("tableInfo", model.getTableInfo())
        .build();

    log.info("Message send >>> {} with action >>> {}", message.destination(), message.action());
    broker.sendMessage(message);
  }

  public void handleChartConfigState(ChartConfigState chartConfigState) {
    if (shortMode) {
      setBreakdownSettingsVisible(breakdownSettingsVisible);
      return;
    }
    boolean showConfig = ChartConfigState.SHOW.equals(chartConfigState);
    log.info("Setting history config visibility to: {} for chart {}", showConfig, model.getChartKey());

    if (chart != null) {
      chart.snapshotSelectionRegion();
    }

    view.setChartConfigState(showConfig);

    if (chart != null) {
      chart.restoreSelectionRegionAfterNextDraw();
    }
  }

  private void handleDetailsButton() {
    if (component == MessageBroker.Component.DASHBOARD) {
      sendShowChartFullMessage();
    } else {
      showChartFullDirect();
    }
  }

  private void showChartFullDirect() {
    ProfileManager profileManager = ServiceLocator.get(ProfileManager.class);
    MessageBroker broker = MessageBroker.getInstance();

    ChartModule chartModule = new ChartModule(
        component,
        model.getChartKey(),
        model.getKey(),
        metric,
        model.getQueryInfo(),
        model.getChartInfo(),
        model.getTableInfo(),
        model.getSqlQueryState(),
        model.getDStore()
    );

    KeyHelper.TitleInfo titleInfo = KeyHelper.getTitle(
        profileManager,
        model.getKey(),
        metric.getYAxis()
    );
    chartModule.setTitle(titleInfo.shortTitle());
    chartModule.setToolTipText(titleInfo.fullTitle());

    chartModule.initializeUI().run();

    ChartDetailDialog dialog = new ChartDetailDialog(chartModule);

    ChartKey chartKey = model.getChartKey();
    Destination destinationRealtime = getDestination(Panel.REALTIME, chartKey);
    Destination destinationHistory = getDestination(Panel.HISTORY, chartKey);
    broker.addReceiver(destinationRealtime, chartModule.getPresenter());
    broker.addReceiver(destinationHistory, chartModule.getPresenter());

    if (detailDialogConsumer != null) {
      detailDialogConsumer.accept(dialog);
    }

    EventDispatcher eventDispatcher = ServiceLocator.get(EventDispatcher.class);

    CollectStartStopListener breakdownDialogListener = new CollectStartStopListener() {
      @Override
      public void fireOnStartCollect(ProfileTaskQueryKey collectKey) {
      }

      @Override
      public void fireOnStopCollect(ProfileTaskQueryKey collectKey) {
        if (dialog.isVisible()
            && chartModule.isReadyRealTimeUpdate()
            && chartModule.getPresenter().getModel().getKey().equals(collectKey)) {
          try {
            chartModule.loadData();
            chartModule.refreshAutoDetail();
          } catch (Exception e) {
            log.error("Error loading data in breakdown detail dialog", e);
          }
        }
      }
    };

    eventDispatcher.addCollectStartStopBreakdownListener(model.getKey(), breakdownDialogListener);

    dialog.addWindowListener(new java.awt.event.WindowAdapter() {
      @Override
      public void windowClosed(java.awt.event.WindowEvent e) {
        broker.deleteReceiver(destinationRealtime, chartModule.getPresenter());
        broker.deleteReceiver(destinationHistory, chartModule.getPresenter());
        eventDispatcher.removeCollectStartStopBreakdownListener(model.getKey());

        if (detailDialogConsumer != null) {
          detailDialogConsumer.accept(null);
        }
      }
    });

    dialog.setVisible(true);
  }

  private Destination getDestination(Panel panel, ChartKey chartKey) {
    return Destination.builder()
        .component(component)
        .module(MessageBroker.Module.CHART)
        .panel(panel)
        .block(Block.CHART)
        .chartKey(chartKey)
        .build();
  }
}
