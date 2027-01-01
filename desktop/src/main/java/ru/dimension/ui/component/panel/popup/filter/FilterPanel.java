package ru.dimension.ui.component.panel.popup.filter;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JToggleButton;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.border.EtchedBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableRowSorter;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.log4j.Log4j2;
import org.jdesktop.swingx.JXTable;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.di.ServiceLocator;
import ru.dimension.tt.api.TT;
import ru.dimension.tt.api.TTRegistry;
import ru.dimension.tt.swing.TTTable;
import ru.dimension.tt.swing.TableUi;
import ru.dimension.tt.swingx.JXTableTables;
import ru.dimension.ui.component.broker.MessageBroker;
import ru.dimension.ui.component.broker.MessageBroker.Panel;
import ru.dimension.ui.component.panel.popup.base.ConfigPopupPanel;
import ru.dimension.ui.helper.ColorHelper;
import ru.dimension.ui.helper.DateHelper;
import ru.dimension.ui.model.chart.ChartRange;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.date.DateLocale;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.model.view.SeriesType;
import ru.dimension.ui.state.ChartKey;
import ru.dimension.ui.view.icon.FilterActiveIcon;
import ru.dimension.ui.view.table.icon.ModelIconProviders;
import ru.dimension.ui.view.table.row.Rows.ColumnRow;

@Log4j2
@Data
@EqualsAndHashCode(callSuper = true)
public class FilterPanel extends ConfigPopupPanel {
  private final MessageBroker.Component component;

  private final JTextField columnsSearch;
  private final JTextField filterSearch;

  private final TTTable<ColumnRow, JXTable> columnsTable;
  private TableRowSorter<?> columnSorter;

  private final GanttPopupPanel filtersPanel;

  private TableInfo tableInfo;
  private Metric metric;
  private SeriesType seriesType = SeriesType.COMMON;
  protected Map<String, Color> seriesColorMap = new HashMap<>();
  private DStore dStore;
  private long begin;
  private long end;

  private List<CProfile> allColumns = new ArrayList<>();

  private CProfile selectedColumn;
  private RealtimeStateProvider realtimeStateProvider;

  private JToggleButton showHideButton;
  private JButton closeButton;
  private JButton clearButton;
  private final JLabel filterActiveIndicator;

  public FilterPanel(MessageBroker.Component component) {
    super(JPanel::new, "Filter >>", "Filter <<");

    this.component = component;

    columnsSearch = new JTextField();
    filterSearch = new JTextField();
    filterActiveIndicator = new JLabel(new FilterActiveIcon(14));
    filterActiveIndicator.setVisible(false);
    filterActiveIndicator.setFocusable(false);
    filterActiveIndicator.setToolTipText("Filter is active");
    filterActiveIndicator.setAlignmentY(java.awt.Component.CENTER_ALIGNMENT);
    filterActiveIndicator.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));

    filtersPanel = new GanttPopupPanel(component, resolveColorHelper());
    filtersPanel.setOnFilterChanged(this::updateFilterState);

    TTRegistry registry = TT.builder()
        .scanPackages("ru.dimension.ui.view.table.row")
        .build();

    this.columnsTable = createColumnTable(registry);

    this.showHideButton = createShowHideButton();
    this.closeButton = createCloseButton();
    this.clearButton = createClearButton();

    initializeListeners();

    updateContent(this::createContentPanel);
    updateControlPanel(this::createControlPanel);

    add(filterActiveIndicator);
    updateFilterState();
  }

  private JPanel createControlPanel() {
    JPanel topBar = new JPanel(new BorderLayout());

    JPanel leftTopBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
    leftTopBar.add(showHideButton);

    JPanel rightTopBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 2));
    rightTopBar.add(clearButton);
    rightTopBar.add(closeButton);

    topBar.add(leftTopBar, BorderLayout.WEST);
    topBar.add(rightTopBar, BorderLayout.EAST);

    return topBar;
  }

  private JPanel createContentPanel() {
    JPanel panel = new JPanel(new BorderLayout());
    panel.setPreferredSize(new Dimension(500, 270));
    panel.setBorder(new EtchedBorder());

    JPanel leftPanel = new JPanel(new BorderLayout());
    leftPanel.add(columnsSearch, BorderLayout.NORTH);
    leftPanel.add(columnsTable.scrollPane(), BorderLayout.CENTER);

    JPanel rightPanel = new JPanel(new BorderLayout());
    rightPanel.add(filterSearch, BorderLayout.NORTH);
    rightPanel.add(filtersPanel, BorderLayout.CENTER);

    JSplitPane splitPane = new JSplitPane(
        JSplitPane.HORIZONTAL_SPLIT, leftPanel, rightPanel);
    splitPane.setDividerLocation(200);
    splitPane.setResizeWeight(0.5);
    splitPane.setOneTouchExpandable(true);
    splitPane.setContinuousLayout(true);

    leftPanel.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));
    rightPanel.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));

    panel.add(splitPane, BorderLayout.CENTER);

    return panel;
  }

  private JButton createCloseButton() {
    JButton btn = new JButton("✕");
    btn.setMargin(new Insets(0, 4, 0, 4));
    btn.setFocusable(false);
    btn.setToolTipText("Close filter panel");
    btn.addActionListener(e -> closePopup());
    return btn;
  }

  private JButton createClearButton() {
    JButton btn = new JButton("Clear");
    btn.setMargin(new Insets(0, 8, 0, 8));
    btn.setFocusable(false);
    btn.setEnabled(false);
    btn.setToolTipText("Clear all filters");
    btn.addActionListener(e -> filtersPanel.clearAllFilters());
    return btn;
  }

  private JToggleButton createShowHideButton() {
    JToggleButton btn = new JToggleButton();
    btn.setSelected(true);
    updateShowHideButtonState(btn);
    btn.setMargin(new Insets(0, 8, 0, 8));
    btn.setFocusable(false);
    btn.addItemListener(e -> updateShowHideButtonState(btn));
    return btn;
  }

  private void updateShowHideButtonState(JToggleButton btn) {
    if (btn.isSelected()) {
      btn.setText("Show");
      setPopupOpacity(1.0f);
      btn.setToolTipText("Panel is fully visible");
    } else {
      btn.setText("Hide");
      setPopupOpacity(0.1f);
      btn.setToolTipText("Panel is hidden");
    }
  }

  private TTTable<ColumnRow, JXTable> createColumnTable(TTRegistry registry) {
    TTTable<ColumnRow, JXTable> tt = JXTableTables.create(
        registry,
        ColumnRow.class,
        TableUi.<ColumnRow>builder()
            .rowIcon(ModelIconProviders.forColumnRow())
            .rowIconInColumn("name")
            .build()
    );

    JXTable table = tt.table();
    table.setShowVerticalLines(true);
    table.setShowHorizontalLines(true);
    table.setGridColor(java.awt.Color.GRAY);
    table.setIntercellSpacing(new java.awt.Dimension(1, 1));
    table.setEditable(false);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

    if (table.getColumnExt("ID") != null) {
      table.getColumnExt("ID").setVisible(false);
    }
    if (table.getColumnExt("Pick") != null) {
      table.getColumnExt("Pick").setVisible(false);
    } else if (table.getColumnExt("pick") != null) {
      table.getColumnExt("pick").setVisible(false);
    }

    columnSorter = new TableRowSorter<>(tt.model());
    table.setRowSorter(columnSorter);

    return tt;
  }

  private void initializeListeners() {
    columnsSearch.getDocument().addDocumentListener(new DocumentListener() {
      @Override public void insertUpdate(DocumentEvent e) { filterColumns(); }
      @Override public void removeUpdate(DocumentEvent e) { filterColumns(); }
      @Override public void changedUpdate(DocumentEvent e) { filterColumns(); }
    });

    filterSearch.getDocument().addDocumentListener(new DocumentListener() {
      @Override public void insertUpdate(DocumentEvent e) { filterFilters(); }
      @Override public void removeUpdate(DocumentEvent e) { filterFilters(); }
      @Override public void changedUpdate(DocumentEvent e) { filterFilters(); }
    });

    columnsTable.table().getSelectionModel().addListSelectionListener(e -> {
      if (!e.getValueIsAdjusting()) {
        int viewRow = columnsTable.table().getSelectedRow();
        if (viewRow >= 0) {
          int modelRow = columnsTable.table().convertRowIndexToModel(viewRow);
          ColumnRow rowItem = columnsTable.model().itemAt(modelRow);
          handleColumnSelection(rowItem);
        } else {
          clearFilters();
        }
      }
    });
  }

  private void handleColumnSelection(ColumnRow rowItem) {
    if (rowItem == null) return;
    this.selectedColumn = allColumns.stream()
        .filter(p -> p.getColName().equals(rowItem.getName()))
        .findFirst()
        .orElse(null);
    if (this.selectedColumn != null) {
      filterSearch.setText("");
      loadFiltersForColumn(this.selectedColumn);
    }
  }

  public void initializeChartPanel(ChartKey chartKey, TableInfo tableInfo, Panel panelType) {
    this.tableInfo = tableInfo;
    this.filtersPanel.setChartKey(chartKey);
    this.filtersPanel.setPanelType(panelType);
    loadColumns();
  }

  public void setDataSource(DStore dStore, Metric metric, long begin, long end) {
    this.dStore = dStore;
    this.metric = metric;
    this.begin = begin;
    this.end = end;
  }

  @Override
  public void setEnabled(boolean enabled) {
    super.setEnabled(enabled);
    updateComponents();
  }

  private void updateComponents() {
    boolean panelEnabled = super.isEnabled();
    columnsSearch.setEnabled(panelEnabled);
    columnsTable.table().setEnabled(panelEnabled);
    filterSearch.setEnabled(panelEnabled);
    filtersPanel.setEnabled(panelEnabled);
    showHideButton.setEnabled(panelEnabled);
    closeButton.setEnabled(panelEnabled);
    clearButton.setEnabled(panelEnabled && hasActiveFilters());
  }

  private void updateFilterState() {
    boolean panelEnabled = super.isEnabled();
    boolean active = hasActiveFilters();
    clearButton.setEnabled(panelEnabled && active);
    filterActiveIndicator.setVisible(active);
    revalidate();
    repaint();
  }

  public void clearFilterPanel() {
    this.selectedColumn = null;
    columnsTable.table().clearSelection();
    filtersPanel.clear();
    columnsSearch.setText("");
    filterSearch.setText("");
  }

  public boolean hasActiveFilters() {
    Map<CProfile, LinkedHashSet<String>> filterMap = filtersPanel.getFilterSelectedMap();
    return filterMap != null
        && !filterMap.isEmpty()
        && filterMap.values().stream().anyMatch(set -> set != null && !set.isEmpty());
  }

  public Map<CProfile, LinkedHashSet<String>> getActiveFilters() {
    return filtersPanel.getFilterSelectedMap();
  }

  public void syncActiveFilters(Map<CProfile, LinkedHashSet<String>> filters) {
    filtersPanel.applyFilterSelection(filters);
    if (isPopupOpen()) {
      selectActiveFilterColumn();
    }
  }

  @Override
  public void openPopup() {
    boolean wasOpen = isPopupOpen();
    super.openPopup();
    if (!wasOpen && isPopupOpen()) {
      selectActiveFilterColumn();
    }
  }

  public void selectActiveFilterColumn() {
    selectDefaultFilterColumn(getActiveFilters());
  }

  private void selectDefaultFilterColumn(Map<CProfile, LinkedHashSet<String>> filters) {
    if (selectedColumn != null || filters == null || allColumns.isEmpty()) {
      return;
    }
    CProfile activeProfile = findActiveFilterProfile(filters);
    if (activeProfile == null) {
      return;
    }
    int modelRow = findColumnRow(activeProfile);
    if (modelRow < 0) {
      return;
    }
    int viewRow = columnsTable.table().convertRowIndexToView(modelRow);
    if (viewRow >= 0) {
      columnsTable.table().setRowSelectionInterval(viewRow, viewRow);
    }
  }

  private CProfile findActiveFilterProfile(Map<CProfile, LinkedHashSet<String>> filters) {
    if (metric != null) {
      LinkedHashSet<String> metricValues = filters.get(metric.getYAxis());
      if (metricValues != null && !metricValues.isEmpty()) {
        return metric.getYAxis();
      }
    }
    return filters.entrySet().stream()
        .filter(entry -> entry.getValue() != null && !entry.getValue().isEmpty())
        .map(Map.Entry::getKey)
        .findFirst()
        .orElse(null);
  }

  private int findColumnRow(CProfile profile) {
    for (int row = 0; row < columnsTable.model().getRowCount(); row++) {
      ColumnRow item = columnsTable.model().itemAt(row);
      if (item != null && item.getName() != null && item.getName().equals(profile.getColName())) {
        return row;
      }
    }
    return -1;
  }

  private void loadColumns() {
    if (tableInfo == null) return;
    allColumns = tableInfo.getCProfiles().stream()
        .filter(profile -> !profile.getCsType().isTimeStamp())
        .collect(Collectors.toList());
    List<ColumnRow> rows = allColumns.stream()
        .map(cProfile -> new ColumnRow(cProfile, false))
        .collect(Collectors.toList());
    columnsTable.setItems(rows);
  }

  private void filterColumns() {
    String searchText = columnsSearch.getText();
    if (columnsTable == null || columnSorter == null) return;
    if (searchText == null || searchText.isEmpty()) {
      columnSorter.setRowFilter(null);
    } else {
      try {
        int nameIndex = columnsTable.model().schema().modelIndexOf("name");
        if (nameIndex >= 0) {
          columnSorter.setRowFilter(RowFilter.regexFilter("(?iu)" + searchText, nameIndex));
        }
      } catch (PatternSyntaxException e) {
        log.warn("Invalid regex pattern", e);
        columnSorter.setRowFilter(null);
      }
    }
  }

  private void loadFiltersForColumn(CProfile column) {
    if (dStore == null || tableInfo == null) return;

    long currentBegin = this.begin;
    long currentEnd = this.end;
    Map<String, Color> currentSeriesColorMap = this.seriesColorMap;

    if (realtimeStateProvider != null) {
      ChartRange currentRange = realtimeStateProvider.provideCurrentRange();
      currentBegin = currentRange.getBegin();
      currentEnd = currentRange.getEnd();
      currentSeriesColorMap = realtimeStateProvider.provideCurrentSeriesColorMap();
    }

    log.info(DateHelper.getDateFormatted(DateLocale.RU, currentBegin));
    log.info(DateHelper.getDateFormatted(DateLocale.RU, currentEnd));

    filtersPanel.setTableInfo(tableInfo);
    filtersPanel.setMetric(metric);
    filtersPanel.setDStore(dStore);
    filtersPanel.setBegin(currentBegin);
    filtersPanel.setEnd(currentEnd);
    filtersPanel.setSeriesType(seriesType);
    filtersPanel.setSeriesColorMap(currentSeriesColorMap);
    filtersPanel.loadData(column, currentSeriesColorMap);
  }

  private void filterFilters() {
    filtersPanel.filter(filterSearch.getText());
  }

  private void clearFilters() {
    this.selectedColumn = null;
    filterSearch.setText("");
    filtersPanel.clear();
  }

  private ColorHelper resolveColorHelper() {
    try {
      return ServiceLocator.get(ColorHelper.class);
    } catch (Exception e) {
      log.warn("Could not resolve ColorHelper for filter panel", e);
      return null;
    }
  }
}
