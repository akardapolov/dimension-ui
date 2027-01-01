package ru.dimension.ui.view.detail;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EtchedBorder;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import org.jdesktop.swingx.JXTaskPane;
import org.jfree.chart.util.IDetailPanel;
import ru.dimension.db.core.DStore;
import ru.dimension.db.metadata.DataType;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.model.profile.cstype.CType;
import ru.dimension.db.model.profile.table.BType;
import ru.dimension.ui.component.broker.MessageBroker;
import ru.dimension.ui.component.chart.SCP;
import ru.dimension.ui.component.module.PreviewModule;
import ru.dimension.ui.component.module.analyze.DetailAction;
import ru.dimension.ui.component.module.api.UnitView;
import ru.dimension.ui.component.module.chart.main.unit.HistoryUnitView;
import ru.dimension.ui.component.module.chart.percentile.PercentileTabPanel;
import ru.dimension.ui.component.module.chart.preview.DetailChartContext;
import ru.dimension.ui.component.module.chart.report.ReportChartView;
import ru.dimension.ui.component.module.preview.spi.RunMode;
import ru.dimension.ui.helper.DateHelper;
import ru.dimension.ui.helper.ProgressBarHelper;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.column.DimensionValuesNames;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.date.DateLocale;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.model.info.gui.ChartInfo;
import ru.dimension.ui.model.view.RangeHistory;
import ru.dimension.ui.model.view.SeriesType;
import ru.dimension.ui.state.ChartKey;
import ru.dimension.ui.state.AutoDetailConfig;
import ru.dimension.ui.state.BreakdownDisplayMode;
import ru.dimension.ui.state.RawDisplayMode;
import ru.dimension.ui.state.SqlQueryState;
import ru.dimension.ui.state.UIState;
import ru.dimension.ui.view.detail.pivot.MainPivotDashboardPanel;
import ru.dimension.ui.view.detail.raw.RawBatchPanel;
import ru.dimension.ui.view.detail.raw.RawDataDashboardPanel;
import ru.dimension.ui.view.detail.top.MainTopDashboardPanel;

@Log4j2
public class DetailDashboardPanel extends JPanel implements IDetailPanel, DetailAction {

  private static final String TAB_TITLE_TOP = "Top";
  private static final String TAB_TITLE_PIVOT = "Pivot";
  private static final String TAB_TITLE_RAW = "Raw";
  private static final String TAB_TITLE_BREAKDOWN = "Breakdown";
  private static final String TAB_TITLE_PERCENTILE = "Percentiles";

  private JPanel mainPanel;

  private final UnitView unitView;
  private final ChartKey chartKey;
  private final QueryInfo queryInfo;
  private final ChartInfo chartInfo;
  private final TableInfo tableInfo;
  private final MessageBroker.Panel panel;
  private final Metric metric;
  private final CProfile cProfile;
  private final ExecutorService executorService;
  private final Map<String, Color> seriesColorMap;
  @Setter
  private SeriesType seriesType;
  @Setter
  private Consumer<String> classPinListener;
  private final SqlQueryState sqlQueryState;
  private final DStore dStore;

  private Map<CProfile, LinkedHashSet<String>> topMapSelected;

  private final ScheduledExecutorService scheduledExecutorService = Executors.newScheduledThreadPool(10);

  private JTabbedPane currentTabs;
  private MainTopDashboardPanel currentTopPanel;
  private MainPivotDashboardPanel currentPivotPanel;
  private JLabel currentRangeLabel;
  private JPanel currentRawPlaceholder;
  private JPanel currentBreakdownPlaceholder;
  private JPanel currentPercentilePlaceholder;
  private PreviewModule currentBreakdownModule;

  private volatile long detailBegin;
  private volatile long detailEnd;

  private int lastSelectedTabIndex = 0;

  private long lastSelectionBegin = 0L;
  private long lastSelectionEnd = 0L;
  private long lastAutoRefreshAt = 0L;
  private long selectionAnchorTimestamp = 0L;

  public DetailDashboardPanel(UnitView unitView,
                              ChartKey chartKey,
                              QueryInfo queryInfo,
                              ChartInfo chartInfo,
                              TableInfo tableInfo,
                              Metric metric,
                              Map<String, Color> seriesColorMap,
                              MessageBroker.Panel panel,
                              SeriesType seriesType,
                              SqlQueryState sqlQueryState,
                              DStore dStore,
                              Map<CProfile, LinkedHashSet<String>> topMapSelected) {
    this.unitView = unitView;
    this.chartKey = chartKey;
    this.queryInfo = queryInfo;
    this.chartInfo = chartInfo;
    this.tableInfo = tableInfo;
    this.metric = metric;
    this.cProfile = metric.getYAxis();
    this.seriesColorMap = seriesColorMap;
    this.panel = panel;
    this.seriesType = seriesType;
    this.sqlQueryState = sqlQueryState;
    this.dStore = dStore;
    this.topMapSelected = topMapSelected;

    this.executorService = Executors.newSingleThreadExecutor();

    initializeUI();
  }

  private void initializeUI() {
    this.setLayout(new BorderLayout());
    this.setBorder(new EtchedBorder());

    this.mainPanel = new JPanel();
    this.mainPanel.setLayout(new GridLayout(1, 1, 3, 3));

    this.add(this.mainPanel, BorderLayout.CENTER);
  }

  @Override
  public void cleanMainPanel() {
    executorService.submit(this::clearPanel);
  }

  private void clearPanel() {
    currentTabs = null;
    currentTopPanel = null;
    currentPivotPanel = null;
    currentRangeLabel = null;
    currentRawPlaceholder = null;
    currentBreakdownPlaceholder = null;
    currentPercentilePlaceholder = null;
    currentBreakdownModule = null;
    mainPanel.removeAll();
    mainPanel.repaint();
    mainPanel.revalidate();
  }

  @Override
  public void loadDataToDetail(long begin, long end) {
    this.lastSelectionBegin = begin;
    this.lastSelectionEnd = end;
    this.lastAutoRefreshAt = System.currentTimeMillis();
    long latest = latestTimestamp();
    this.selectionAnchorTimestamp = latest > 0 ? latest : end;
    executorService.submit(() -> loadDetailData(begin, end));
  }

  public void requestAutoRefresh() {
    AutoDetailConfig autoConfig = UIState.INSTANCE.getAutoDetailConfig(chartKey);
    if (autoConfig == null || !autoConfig.isDetailAuto()) {
      return;
    }
    if (lastSelectionEnd <= lastSelectionBegin) {
      return;
    }
    lastAutoRefreshAt = System.currentTimeMillis();
    long[] window = resolveAutoWindow();
    executorService.submit(() -> refreshDetailData(window[0], window[1]));
  }

  public void forceAutoRefresh() {
    if (lastSelectionEnd <= lastSelectionBegin) {
      return;
    }
    lastAutoRefreshAt = System.currentTimeMillis();
    long[] window = resolveAutoWindow();
    executorService.submit(() -> refreshDetailData(window[0], window[1]));
  }

  private long[] resolveAutoWindow() {
    long latest = latestTimestamp();
    long anchor = selectionAnchorTimestamp > 0 ? selectionAnchorTimestamp : lastSelectionEnd;
    long shift = Math.max(0L, latest - anchor);
    return new long[]{lastSelectionBegin + shift, lastSelectionEnd + shift};
  }

  private long latestTimestamp() {
    try {
      return sqlQueryState.getLastTimestamp(chartKey.getProfileTaskQueryKey());
    } catch (Exception e) {
      log.warn("Could not resolve latest timestamp for auto detail window", e);
      return 0L;
    }
  }

  private void loadDetailData(long begin, long end) {
    currentTopPanel = null;
    currentPivotPanel = null;
    currentRangeLabel = null;
    currentRawPlaceholder = null;
    currentBreakdownPlaceholder = null;
    currentPercentilePlaceholder = null;
    currentBreakdownModule = null;
    this.detailBegin = begin;
    this.detailEnd = end;
    mainPanel.removeAll();
    mainPanel.add(ProgressBarHelper.createProgressBar("Loading, please wait..."));
    mainPanel.repaint();
    mainPanel.revalidate();

    try {
      JTabbedPane tabs = new JTabbedPane();

      Map<CProfile, LinkedHashSet<String>> actualTopMapSelected = resolveTopMapSelected();

      addTopTab(tabs, begin, end, actualTopMapSelected);
      addPivotTab(tabs, begin, end);
      addRawTab(tabs);
      addRangeTab(tabs, begin, end);
      addBreakdownTab(tabs, actualTopMapSelected);
      addPercentileTab(tabs, actualTopMapSelected);

      displayTabs(tabs);
      currentTabs = tabs;
      tabs.addChangeListener(e -> {
        JTabbedPane source = (JTabbedPane) e.getSource();
        lastSelectedTabIndex = source.getSelectedIndex();
      });
      restoreSelectedTab(tabs);
    } catch (Exception exception) {
      log.catching(exception);
    }
  }

  private void refreshDetailData(long begin, long end) {
    JTabbedPane tabs = this.currentTabs;
    MainTopDashboardPanel topPanel = this.currentTopPanel;

    if (tabs == null || topPanel == null) {
      loadDetailData(begin, end);
      return;
    }

    MainPivotDashboardPanel pivotPanel = this.currentPivotPanel;
    if (pivotPanel != null) {
      pivotPanel.refreshAuto(begin, end);
    }
    topPanel.refreshAuto(begin, end);

    this.detailBegin = begin;
    this.detailEnd = end;
    refreshRawTab(tabs, begin, end);
    refreshBreakdownTab(begin, end);
    refreshPercentileTab(tabs, begin, end);
    updateRangeLabel(begin, end);
  }

  private void updateRangeLabel(long begin, long end) {
    JLabel rangeLabel = this.currentRangeLabel;
    if (rangeLabel == null) {
      return;
    }
    SwingUtilities.invokeLater(() ->
        rangeLabel.setText(DateHelper.getDateFormattedRange(DateLocale.RU, begin, end, false)));
  }

  private void restoreSelectedTab(JTabbedPane tabs) {
    int selectedIndex = Math.min(lastSelectedTabIndex, Math.max(0, tabs.getTabCount() - 1));
    tabs.setSelectedIndex(selectedIndex);
  }

  private boolean isPercentileTabSupported() {
    if (!RunMode.HISTORY.equals(resolveRunMode())) {
      return false;
    }

    if (!BType.BERKLEYDB.equals(tableInfo.getBackendType())) {
      return false;
    }

    GroupFunction groupFunction = metric.getSafeGroupFunction();
    if (!(GroupFunction.SUM.equals(groupFunction)
        || GroupFunction.AVG.equals(groupFunction)
        || GroupFunction.COUNT.equals(groupFunction))) {
      return false;
    }

    DataType dataType = cProfile.getCsType().getDType();
    if (DataType.MAP.equals(dataType) || DataType.ARRAY.equals(dataType)) {
      return false;
    }

    if (GroupFunction.COUNT.equals(groupFunction)) {
      return true;
    }

    CType cType = cProfile.getCsType().getCType();
    return cType == CType.INT || cType == CType.LONG || cType == CType.FLOAT || cType == CType.DOUBLE;
  }

  private void addPercentileTab(JTabbedPane tabs, Map<CProfile, LinkedHashSet<String>> actualTopMapSelected) {
    if (!isPercentileTabSupported()) {
      return;
    }

    JPanel placeholder = new JPanel(new BorderLayout());
    currentPercentilePlaceholder = placeholder;
    tabs.addTab(TAB_TITLE_PERCENTILE, placeholder);

    AtomicBoolean started = new AtomicBoolean(false);
    tabs.addChangeListener(e -> {
      JTabbedPane source = (JTabbedPane) e.getSource();
      int index = source.indexOfComponent(placeholder);
      if (index < 0 || source.getSelectedIndex() != index) {
        return;
      }
      if (!started.compareAndSet(false, true)) {
        return;
      }

      Consumer<String> pin = classPinListener != null ? classPinListener : className -> {
      };
      source.setComponentAt(index, new PercentileTabPanel(
          dStore, queryInfo.getName(), metric, detailBegin, detailEnd, actualTopMapSelected, pin));
    });
  }

  private void refreshPercentileTab(JTabbedPane tabs, long begin, long end) {
    JPanel placeholder = this.currentPercentilePlaceholder;
    if (placeholder == null) {
      return;
    }

    int index = tabs.indexOfTab(TAB_TITLE_PERCENTILE);
    if (index < 0 || tabs.getComponentAt(index) == placeholder) {
      return;
    }

    Consumer<String> pin = classPinListener != null ? classPinListener : className -> {
    };
    SwingUtilities.invokeLater(() -> tabs.setComponentAt(index, new PercentileTabPanel(
        dStore, queryInfo.getName(), metric, begin, end, resolveTopMapSelected(), pin)));
  }

  private String[] getTableColumnNames() {
    return new String[]{
        DimensionValuesNames.COLOR.getColName(),
        DimensionValuesNames.VALUE.getColName()
    };
  }

  private JXTaskPane createTaskPane(String title, JComponent content) {
    JXTaskPane pane = new JXTaskPane();
    ((JComponent) pane.getContentPane()).setBorder(BorderFactory.createEmptyBorder());
    pane.setTitle(title);
    pane.setAnimated(false);
    pane.add(content);
    return pane;
  }

  private Map<CProfile, LinkedHashSet<String>> resolveTopMapSelected() {
    Map<CProfile, LinkedHashSet<String>> actualTopMapSelected = topMapSelected;
    if (SeriesType.CUSTOM.equals(seriesType)) {
      if (actualTopMapSelected == null) {
        actualTopMapSelected = new HashMap<>();
      }
      actualTopMapSelected.computeIfAbsent(cProfile, k -> new LinkedHashSet<>(seriesColorMap.keySet()));
    }
    return actualTopMapSelected;
  }

  private void addTopTab(JTabbedPane tabs, long begin, long end,
                         Map<CProfile, LinkedHashSet<String>> actualTopMapSelected) {
    currentTopPanel = new MainTopDashboardPanel(
        dStore, scheduledExecutorService, tableInfo, metric, cProfile,
        begin, end, seriesColorMap, seriesType, actualTopMapSelected);
    tabs.add(TAB_TITLE_TOP, currentTopPanel);
  }

  private void addPivotTab(JTabbedPane tabs, long begin, long end) {
    if (GroupFunction.COUNT.equals(metric.getGroupFunction())) {
      if (Objects.isNull(seriesType) || SeriesType.COMMON.equals(seriesType)) {
        currentPivotPanel = new MainPivotDashboardPanel(
            dStore, scheduledExecutorService, tableInfo, metric,
            cProfile, begin, end, seriesColorMap, chartKey);
        tabs.add(TAB_TITLE_PIVOT, currentPivotPanel);
      }
    }
  }

  private void addRawTab(JTabbedPane tabs) {
    JPanel rawPlaceholder = new JPanel(new BorderLayout());
    currentRawPlaceholder = rawPlaceholder;
    tabs.addTab(TAB_TITLE_RAW, rawPlaceholder);

    tabs.addChangeListener(e -> handleRawTabSelection(e, rawPlaceholder));
  }

  private void addRangeTab(JTabbedPane tabs, long begin, long end) {
    int separatorIndex = tabs.getTabCount();
    tabs.addTab("", new JPanel());
    tabs.setEnabledAt(separatorIndex, false);
    currentRangeLabel = new JLabel(DateHelper.getDateFormattedRange(DateLocale.RU, begin, end, false));
    tabs.setTabComponentAt(separatorIndex, createTextSeparator(currentRangeLabel));
  }

  private void addBreakdownTab(JTabbedPane tabs, Map<CProfile, LinkedHashSet<String>> actualTopMapSelected) {
    JPanel breakdownPlaceholder = new JPanel(new BorderLayout());
    currentBreakdownPlaceholder = breakdownPlaceholder;
    tabs.addTab(TAB_TITLE_BREAKDOWN, breakdownPlaceholder);

    tabs.addChangeListener(e -> handleTabSelection(e, breakdownPlaceholder));
  }

  private void refreshRawTab(JTabbedPane tabs, long begin, long end) {
    JPanel placeholder = this.currentRawPlaceholder;
    if (placeholder == null) {
      return;
    }

    int index = tabs.indexOfTab(TAB_TITLE_RAW);
    if (index < 0 || tabs.getComponentAt(index) == placeholder) {
      return;
    }

    AutoDetailConfig autoConfig = UIState.INSTANCE.getAutoDetailConfig(chartKey);
    RawDisplayMode rawDisplayMode = autoConfig != null ? autoConfig.getRawDisplayMode() : RawDisplayMode.TABLE;

    if (RawDisplayMode.AGGREGATED.equals(rawDisplayMode)
        && tabs.getComponentAt(index) instanceof RawBatchPanel rawBatchPanel) {
      rawBatchPanel.refreshAuto(begin, end);
      return;
    }

    initializeRawTab(tabs, index, placeholder, begin, end);
  }

  private void refreshBreakdownTab(long begin, long end) {
    PreviewModule module = this.currentBreakdownModule;
    if (module == null) {
      return;
    }

    SwingUtilities.invokeLater(() -> module.refreshBreakdownRange(begin, end));
  }

  private ChartInfo createCustomRangeChartInfo(long begin, long end) {
    ChartInfo chartInfoCopy = chartInfo.copy();
    chartInfoCopy.setRangeHistory(RangeHistory.CUSTOM);
    chartInfoCopy.setCustomBegin(begin);
    chartInfoCopy.setCustomEnd(end);
    return chartInfoCopy;
  }

  private RunMode resolveRunMode() {
    if (unitView instanceof HistoryUnitView || unitView instanceof ReportChartView) {
      return RunMode.HISTORY;
    }
    return RunMode.REALTIME;
  }

  private void handleRawTabSelection(javax.swing.event.ChangeEvent e, JPanel rawPlaceholder) {
    JTabbedPane sourceTabbedPane = (JTabbedPane) e.getSource();
    int selectedIndex = sourceTabbedPane.getSelectedIndex();

    if (selectedIndex == -1) {
      return;
    }

    boolean isRawTab = TAB_TITLE_RAW.equals(sourceTabbedPane.getTitleAt(selectedIndex))
        && sourceTabbedPane.getComponentAt(selectedIndex) == rawPlaceholder;

    if (isRawTab) {
      initializeRawTab(sourceTabbedPane, selectedIndex, rawPlaceholder, detailBegin, detailEnd);
    }
  }

  private void handleTabSelection(javax.swing.event.ChangeEvent e, JPanel breakdownPlaceholder) {
    JTabbedPane sourceTabbedPane = (JTabbedPane) e.getSource();
    int selectedIndex = sourceTabbedPane.getSelectedIndex();

    if (selectedIndex == -1) {
      return;
    }

    boolean isBreakdownTab = TAB_TITLE_BREAKDOWN.equals(sourceTabbedPane.getTitleAt(selectedIndex))
        && sourceTabbedPane.getComponentAt(selectedIndex) == breakdownPlaceholder;

    if (isBreakdownTab) {
      initializeBreakdownTab(sourceTabbedPane, selectedIndex, breakdownPlaceholder, detailBegin, detailEnd);
    }
  }

  private void initializeRawTab(JTabbedPane sourceTabbedPane,
                                int selectedIndex,
                                JPanel rawPlaceholder,
                                long begin,
                                long end) {
    log.info("Lazy initializing '{}' tab content in background.", TAB_TITLE_RAW);

    rawPlaceholder.add(ProgressBarHelper.createProgressBar("Initializing..."), BorderLayout.CENTER);
    rawPlaceholder.revalidate();
    rawPlaceholder.repaint();

    scheduledExecutorService.submit(() -> {
      try {
        boolean isRealtimePanel = MessageBroker.Panel.REALTIME.equals(panel);

        Map<String, Color> filterColors = GroupFunction.COUNT.equals(metric.getGroupFunction())
            ? seriesColorMap
            : null;

        AutoDetailConfig autoConfig = UIState.INSTANCE.getAutoDetailConfig(chartKey);
        RawDisplayMode rawDisplayMode = autoConfig != null ? autoConfig.getRawDisplayMode() : RawDisplayMode.TABLE;

        JComponent rawComponent;
        if (RawDisplayMode.AGGREGATED.equals(rawDisplayMode)) {
          rawComponent = new RawBatchPanel(
              chartKey, dStore, tableInfo, cProfile, metric, begin, end, seriesColorMap);
        } else {
          rawComponent = new RawDataDashboardPanel(
              dStore, tableInfo, cProfile, begin, end, !isRealtimePanel, filterColors);
        }

        JComponent componentToAdd = rawComponent;
        SwingUtilities.invokeLater(
            () -> sourceTabbedPane.setComponentAt(selectedIndex, componentToAdd));
      } catch (Exception e) {
        log.error("Failed to initialize Raw tab content", e);
        SwingUtilities.invokeLater(() -> {
          JPanel errorPanel = new JPanel();
          errorPanel.add(new JLabel("Error loading data. See logs for details."));
          sourceTabbedPane.setComponentAt(selectedIndex, errorPanel);
        });
      }
    });
  }

  private void initializeBreakdownTab(JTabbedPane sourceTabbedPane, int selectedIndex, JPanel breakdownPlaceholder,
                                      long begin, long end) {
    log.info("Lazy initializing '{}' tab content.", TAB_TITLE_BREAKDOWN);

    ChartInfo chartInfoCopy = createCustomRangeChartInfo(begin, end);
    RunMode runMode = resolveRunMode();
    DetailChartContext detailContext = new DetailChartContext(seriesColorMap, resolveTopMapSelected());

    ProfileTaskQueryKey key = chartKey.getProfileTaskQueryKey();

    AutoDetailConfig autoConfig = UIState.INSTANCE.getAutoDetailConfig(this.chartKey);
    boolean breakdownShortMode = autoConfig == null
        || BreakdownDisplayMode.SHORT.equals(autoConfig.getBreakdownDisplayMode());
    int breakdownColumns = autoConfig != null ? autoConfig.getBreakdownColumns() : 3;

    PreviewModule previewModule = new PreviewModule(
        runMode, key, metric, queryInfo, chartInfoCopy, tableInfo, sqlQueryState, dStore, detailContext,
        breakdownShortMode, breakdownColumns);

    this.currentBreakdownModule = previewModule;

    SwingUtilities.invokeLater(
        () -> sourceTabbedPane.setComponentAt(selectedIndex, previewModule.getComponent()));
  }

  private void displayTabs(JTabbedPane tabs) {
    mainPanel.removeAll();
    mainPanel.repaint();
    mainPanel.revalidate();
    mainPanel.add(tabs);
  }

  public void updateSeriesColor(Map<CProfile, LinkedHashSet<String>> topMapSelected,
                                Map<String, Color> newSeriesColorMap) {
    this.topMapSelected = topMapSelected;
    seriesColorMap.clear();
    seriesColorMap.putAll(newSeriesColorMap);
  }

  private static JComponent createTextSeparator(JLabel label) {
    label.setForeground(new Color(0x0A8D0A));
    label.setFont(scaleFontSize(label.getFont()));

    return new JPanel(new BorderLayout()) {
      {
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));

        add(label, BorderLayout.WEST);

        JSeparator separator = new JSeparator(SwingConstants.VERTICAL);
        separator.setPreferredSize(new Dimension(1, 20));
        add(separator, BorderLayout.EAST);
      }
    };
  }

  private static Font scaleFontSize(Font currentFont) {
    float newSize = currentFont.getSize() * 1.2f;
    return currentFont.deriveFont(newSize);
  }
}
