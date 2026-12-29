package ru.dimension.ui.component.module.report.design;

import static ru.dimension.ui.helper.ProgressBarHelper.createProgressBar;
import static ru.dimension.ui.laf.LafColorGroup.CONFIG_PANEL;
import static ru.dimension.ui.laf.LafColorGroup.REPORT;

import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EtchedBorder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.log4j.Log4j2;
import org.jdesktop.swingx.JXTable;
import org.jdesktop.swingx.JXTaskPaneContainer;
import org.jdesktop.swingx.JXTitledSeparator;
import org.jdesktop.swingx.VerticalLayout;
import org.jdesktop.swingx.plaf.basic.CalendarHeaderHandler;
import org.jdesktop.swingx.plaf.basic.SpinningCalendarHeaderHandler;
import org.painlessgridbag.PainlessGridBag;
import ru.dimension.tt.api.TT;
import ru.dimension.tt.api.TTRegistry;
import ru.dimension.tt.swing.TTTable;
import ru.dimension.tt.swing.TableUi;
import ru.dimension.tt.swingx.JXTableTables;
import ru.dimension.ui.component.module.chart.ReportChartModule;
import ru.dimension.ui.component.panel.CollapseCardPanel;
import ru.dimension.ui.helper.ChartCardRevealHelper;
import ru.dimension.ui.helper.DateHelper;
import ru.dimension.ui.helper.DesignHelper;
import ru.dimension.ui.helper.GUIHelper;
import ru.dimension.ui.helper.PGHelper;
import ru.dimension.ui.helper.SwingTaskRunner;
import ru.dimension.ui.laf.LaF;
import ru.dimension.ui.laf.LafColorGroup;
import ru.dimension.ui.model.chart.ChartRange;
import ru.dimension.ui.model.view.RangeHistory;
import ru.dimension.ui.state.UIState;
import ru.dimension.ui.view.panel.DateTimePicker;
import ru.dimension.ui.view.table.icon.ModelIconProviders;
import ru.dimension.ui.view.table.row.Rows.DesignRow;

@Log4j2
@Data
@EqualsAndHashCode(callSuper = true)
public class DesignView extends JPanel {

  private final DesignModel model;
  private final JSplitPane mainSplitPane;
  private final JSplitPane modelSplitPane;
  private final JSplitPane configChartsSplitPane;

  private final TTRegistry registry;
  private final TTTable<DesignRow, JXTable> designTable;

  private final JCheckBox collapseCard;
  private final DateTimePicker dateTimePickerFrom;
  private final DateTimePicker dateTimePickerTo;
  private final JLabel lblFrom;
  private final JLabel lblTo;
  private final JButton showButton;
  private final JButton clearButton;
  private final JButton saveButton;
  private final JButton reportButton;
  private final JButton deleteButton;
  private final JXTaskPaneContainer cardContainer;
  private final JXTaskPaneContainer chartContainer;
  private final JScrollPane cardScrollPane;
  private final JScrollPane chartScrollPane;

  private static final int MIN_FILL_HEIGHT = 300;
  private int lastFill = -1;

  private final CollapseCardPanel collapseCardPanel;

  private List<File> designSaveDirs;

  private boolean programmaticDateUpdate = false;

  private final ExecutorService executor = Executors.newSingleThreadExecutor();

  public DesignView(DesignModel model) {
    this.model = model;

    this.registry = TT.builder()
        .scanPackages("ru.dimension.ui.view.table.row")
        .build();

    this.mainSplitPane = GUIHelper.getJSplitPane(JSplitPane.HORIZONTAL_SPLIT, 10, 240);
    this.modelSplitPane = GUIHelper.getJSplitPane(JSplitPane.VERTICAL_SPLIT, 10, 250);
    this.configChartsSplitPane = GUIHelper.getJSplitPane(JSplitPane.VERTICAL_SPLIT, 10, 50);

    this.designTable = createDesignTable();

    this.collapseCard = createCollapseCheckBox();
    this.showButton = createShowButton();
    this.clearButton = createClearButton();
    this.saveButton = createSaveButton();
    this.reportButton = createGenerateReportButton();
    this.deleteButton = createDeleteButton();
    this.lblFrom = new JLabel("From");
    this.lblTo = new JLabel("To");
    this.dateTimePickerFrom = createDateTimePicker();
    this.dateTimePickerTo = createDateTimePicker();
    this.cardContainer = initContainerCard();
    this.cardScrollPane = createCardScrollPane();
    this.chartContainer = initChartContainer();
    this.chartScrollPane = createChartScrollPane();
    this.collapseCardPanel = new CollapseCardPanel();
    this.collapseCardPanel.setCollapseCheckBoxEnabled(false);

    this.designSaveDirs = new ArrayList<>();

    initDateTimePickers();
    setupDateChangeListeners();
    setupLayout();
  }

  private void setupLayout() {
    loadDesignConfiguration();
    modelSplitPane.setTopComponent(createModelPane());
    modelSplitPane.setBottomComponent(cardScrollPane);
    mainSplitPane.setLeftComponent(modelSplitPane);
    mainSplitPane.setRightComponent(createConfigChartsPanel());
    addMainSplitPaneToThis();
  }

  private void addMainSplitPaneToThis() {
    PainlessGridBag gbl = new PainlessGridBag(this, PGHelper.getPGConfig(), false);
    gbl.row().cellXYRemainder(mainSplitPane).fillXY();
    gbl.done();
  }

  private JSplitPane createConfigChartsPanel() {
    JPanel configPanel = createConfigPanel();
    configChartsSplitPane.setTopComponent(configPanel);
    configChartsSplitPane.setBottomComponent(chartScrollPane);
    configChartsSplitPane.setDividerLocation(50);
    return configChartsSplitPane;
  }

  private JPanel createConfigPanel() {
    JPanel configPanel = new JPanel();
    configPanel.setBorder(new EtchedBorder());

    PainlessGridBag gblConfig = new PainlessGridBag(configPanel, PGHelper.getPGConfig(), false);
    gblConfig.row()
        .cell(lblFrom).cell(dateTimePickerFrom)
        .cell(lblTo).cell(dateTimePickerTo)
        .cell(showButton)
        .cell(clearButton)
        .cell(saveButton)
        .cell(reportButton)
        .cell(deleteButton)
        .cell(collapseCardPanel)
        .cell()
        .cell(new JLabel()).fillX();
    gblConfig.done();
    return configPanel;
  }

  private JPanel createModelPane() {
    JPanel panel = new JPanel();
    LaF.setBackgroundConfigPanel(CONFIG_PANEL, panel);
    panel.setBorder(new EtchedBorder());

    PainlessGridBag gbl = new PainlessGridBag(panel, PGHelper.getPGConfig(), false);
    gbl.row().cell(new JXTitledSeparator("Design")).fillX();
    gbl.row().cell(designTable.scrollPane()).fillXY();
    gbl.done();

    return panel;
  }

  private TTTable<DesignRow, JXTable> createDesignTable() {
    TTTable<DesignRow, JXTable> tt = JXTableTables.create(
        registry,
        DesignRow.class,
        TableUi.<DesignRow>builder()
            .rowIcon(ModelIconProviders.forDesignRow())
            .rowIconInColumn("name")
            .build()
    );

    JXTable table = tt.table();
    table.setShowVerticalLines(true);
    table.setShowHorizontalLines(true);
    table.setEditable(false);

    return tt;
  }

  void loadDesignConfigurationByName(String designName) {
    // Add single row
    List<DesignRow> currentItems = new ArrayList<>(designTable.model().items());
    currentItems.add(new DesignRow(designName));
    designTable.setItems(currentItems);

    LocalDateTime dateTime = DesignHelper.parseDesignDate(designName);
    String folderDate = dateTime.format(DesignHelper.getFileFormatFormatter());

    designSaveDirs.add(new File(model.getFilesHelper().getDesignDir(), folderDate));
  }

  void loadDesignConfiguration() {
    designSaveDirs.clear();

    File designFolder = new File(model.getFilesHelper().getDesignDir());

    if (!designFolder.exists() || !designFolder.isDirectory()) {
      designTable.setItems(Collections.emptyList());
      return;
    }

    File[] folders = designFolder.listFiles(File::isDirectory);
    if (folders == null) {
      designTable.setItems(Collections.emptyList());
      return;
    }

    for (File folder : folders) {
      File[] files = folder.listFiles();
      if (files == null) {
        continue;
      }

      boolean hasJsonFile = Arrays.stream(files)
          .anyMatch(file -> file.isFile() && file.getName().toLowerCase().endsWith(".json"));

      if (hasJsonFile) {
        designSaveDirs.add(folder);
      } else if (files.length == 0) {
        folder.delete(); // Delete empty folders
      }
    }

    Collections.reverse(designSaveDirs);

    List<DesignRow> rows = new ArrayList<>();
    for (File folder : designSaveDirs) {
      try {
        LocalDateTime dateTime = DesignHelper.parseFolderDate(folder.getName());
        String designName = DesignHelper.formatDesignName(dateTime);
        rows.add(new DesignRow(designName));
      } catch (DateTimeParseException e) {
        log.warn("Invalid folder name format: {}", folder.getName(), e);
      }
    }
    designTable.setItems(rows);
  }

  private JXTaskPaneContainer initContainerCard() {
    JXTaskPaneContainer container = new JXTaskPaneContainer();
    LaF.setBackgroundColor(LafColorGroup.REPORT, container);
    container.setBackgroundPainter(null);
    return container;
  }

  private JScrollPane createCardScrollPane() {
    JPanel cardPanel = new JPanel(new VerticalLayout());
    LaF.setBackgroundColor(REPORT, cardPanel);
    cardPanel.add(collapseCard);
    cardPanel.add(cardContainer);

    JScrollPane scrollPane = new JScrollPane();
    GUIHelper.setScrolling(scrollPane);
    scrollPane.setViewportView(cardPanel);
    return scrollPane;
  }

  private JXTaskPaneContainer initChartContainer() {
    JXTaskPaneContainer container = new JXTaskPaneContainer();
    LaF.setBackgroundColor(LafColorGroup.REPORT, container);
    container.setBackgroundPainter(null);
    return container;
  }

  private JScrollPane createChartScrollPane() {
    JPanel chartPanel = new JPanel(new VerticalLayout());
    LaF.setBackgroundColor(REPORT, chartPanel);
    chartPanel.add(chartContainer);

    JScrollPane scrollPane = new JScrollPane();
    GUIHelper.setScrolling(scrollPane);
    scrollPane.setViewportView(chartPanel);

    scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
      @Override
      public void componentResized(ComponentEvent e) {
        updateFill();
      }
    });

    return scrollPane;
  }

  private void updateFill() {
    int target = computeFill();
    if (target <= 0 || target == lastFill) {
      return;
    }
    lastFill = target;
    for (java.awt.Component card : chartContainer.getComponents()) {
      if (card instanceof ReportChartModule module) {
        module.setFillHeight(target);
      }
    }
    chartContainer.revalidate();
  }

  private int computeFill() {
    int extent = chartScrollPane.getViewport().getExtentSize().height;
    if (extent <= 0) {
      return -1;
    }
    Insets cc = chartContainer.getInsets();
    int available = extent - cc.top - cc.bottom;
    return Math.max(MIN_FILL_HEIGHT, available);
  }

  private void initDateTimePickers() {
    Map.Entry<Date, Date> range = DateHelper.getRangeDate();
    Date defaultFrom = range.getKey();
    Date defaultTo = range.getValue();

    dateTimePickerFrom.setDate(defaultFrom);
    dateTimePickerTo.setDate(defaultTo);

    model.getDesignDateRanges().put("default", Map.entry(defaultFrom, defaultTo));
  }

  public void setDatesWithoutValidation(Date from, Date to) {
    programmaticDateUpdate = true;
    dateTimePickerFrom.setDate(from);
    dateTimePickerTo.setDate(to);
    programmaticDateUpdate = false;
  }

  private void setupDateChangeListeners() {
    PropertyChangeListener dateChangeListener = evt -> {
      if (programmaticDateUpdate || !"date".equals(evt.getPropertyName())) {
        return;
      }

      String currentDesign = model.getLoadedDesignFolder();
      if (currentDesign.isEmpty()) currentDesign = "default";

      Entry<Date, Date> lastRange = model.getDesignDateRanges().get(currentDesign);
      if (lastRange == null) {
        lastRange = model.getDesignDateRanges().get("default");
        if (lastRange == null) {
          lastRange = Map.entry(new Date(), new Date());
        }
      }

      Date lastValidFrom = lastRange.getKey();
      Date lastValidTo = lastRange.getValue();

      boolean fromChanged = evt.getSource() == dateTimePickerFrom;
      Date newDate = (Date) evt.getNewValue();

      Date candidateFrom = fromChanged ? newDate : dateTimePickerFrom.getDate();
      Date candidateTo = fromChanged ? dateTimePickerTo.getDate() : newDate;

      if (candidateTo.before(candidateFrom)) {
        if (fromChanged) {
          dateTimePickerFrom.setDate(lastValidFrom);
        } else {
          dateTimePickerTo.setDate(lastValidTo);
        }

        JOptionPane.showMessageDialog(
            this,
            "Start date must be before the end date",
            "Invalid Date Range",
            JOptionPane.ERROR_MESSAGE);
        return;
      }

      lastValidFrom = candidateFrom;
      lastValidTo = candidateTo;

      ChartRange chartRange = new ChartRange(lastValidFrom.getTime(), lastValidTo.getTime());
      UIState.INSTANCE.putHistoryRangeAll(model.getComponent().name(), RangeHistory.CUSTOM);
      UIState.INSTANCE.putHistoryCustomRangeAll(model.getComponent().name(), chartRange);

      model.getDesignDateRanges().put(currentDesign, Map.entry(candidateFrom, candidateTo));
    };

    dateTimePickerFrom.addPropertyChangeListener(dateChangeListener);
    dateTimePickerTo.addPropertyChangeListener(dateChangeListener);
  }

  private DateTimePicker createDateTimePicker() {
    DateTimePicker picker = new DateTimePicker();
    SimpleDateFormat format = new SimpleDateFormat(DesignHelper.DATE_FORMAT_PATTERN);
    picker.setFormats(format);
    picker.setTimeFormat(format);
    UIManager.put(CalendarHeaderHandler.uiControllerID, SpinningCalendarHeaderHandler.class.getName());
    picker.getMonthView().setZoomable(true);
    return picker;
  }

  private JButton createDeleteButton() {
    JButton button = new JButton("Delete");
    button.setToolTipText("Delete saved design");
    button.setMnemonic('D');
    button.setEnabled(false);
    return button;
  }

  private JButton createGenerateReportButton() {
    JButton button = new JButton("Report");
    button.setToolTipText("Generate report");
    button.setMnemonic('T');
    button.setEnabled(false);
    return button;
  }

  private JButton createSaveButton() {
    JButton button = new JButton("Save");
    button.setToolTipText("Save design");
    button.setMnemonic('S');
    button.setEnabled(false);
    return button;
  }

  private JCheckBox createCollapseCheckBox() {
    JCheckBox checkBox = new JCheckBox("Collapse all");
    checkBox.setMnemonic('A');
    checkBox.setVisible(false);
    return checkBox;
  }

  private JButton createShowButton() {
    JButton button = new JButton("Show");
    button.setMnemonic('H');
    button.setEnabled(false);
    return button;
  }

  private JButton createClearButton() {
    JButton button = new JButton("Clear");
    button.setMnemonic('C');
    button.setEnabled(false);
    return button;
  }

  public void addChartCard(ReportChartModule taskPane,
                           BiConsumer<ReportChartModule, Exception> onComplete) {

    addChartCard(taskPane);

    SwingTaskRunner.runWithProgress(
        taskPane,
        executor,
        taskPane::initializeUI,
        e -> {
          removeChartCard(taskPane);
          onComplete.accept(null, e);
        },
        () -> createProgressBar("Loading, please wait..."),
        () -> onComplete.accept(taskPane, null)
    );
  }

  public void addChartCard(ReportChartModule taskPane) {
    if (lastFill > 0) {
      taskPane.setFillHeight(lastFill);
    }
    chartContainer.add(taskPane);
    chartContainer.revalidate();
    chartContainer.repaint();
  }

  public void removeChartCard(ReportChartModule taskPane) {
    if (taskPane != null) {
      chartContainer.remove(taskPane);
      chartContainer.revalidate();
      chartContainer.repaint();
    }
  }

  public void revealChartCard(ReportChartModule taskPane) {
    ChartCardRevealHelper.revealCentered(taskPane, chartScrollPane.getViewport());
  }

  public void updateButtonStates() {
    boolean hasCharts = model.hasCharts();
    boolean hasCards = !model.getMapReportData().isEmpty();

    showButton.setEnabled(hasCharts);
    clearButton.setEnabled(hasCharts);
    reportButton.setEnabled(hasCharts);
    deleteButton.setEnabled(hasCharts);
    collapseCardPanel.setCollapseCheckBoxEnabled(hasCharts);

    collapseCard.setVisible(hasCards);
  }

  public void setEnabledButton(boolean show, boolean clear, boolean save, boolean report, boolean delete) {
    showButton.setEnabled(show);
    clearButton.setEnabled(clear);
    saveButton.setEnabled(save);
    reportButton.setEnabled(report);
    deleteButton.setEnabled(delete);
  }
}