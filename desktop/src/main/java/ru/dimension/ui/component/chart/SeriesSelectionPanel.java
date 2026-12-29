package ru.dimension.ui.component.chart;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import lombok.extern.log4j.Log4j2;
import org.jdesktop.swingx.JXTable;
import ru.dimension.db.model.output.GanttColumnCount;
import ru.dimension.ui.helper.GUIHelper;
import ru.dimension.ui.model.column.ColumnNames;
import ru.dimension.ui.model.table.JXTableCase;
import ru.dimension.ui.view.table.RowPickActions;

@Log4j2
public class SeriesSelectionPanel extends JPanel {

  private static final int PANEL_WIDTH = 280;

  private final Consumer<String> runAction;

  private JXTableCase seriesSelectable;
  private JTextField seriesSearch;
  private JScrollPane tableScrollPane;

  private boolean blockRunAction = false;
  private final java.util.concurrent.atomic.AtomicBoolean actionQueued = new java.util.concurrent.atomic.AtomicBoolean(false);
  private volatile boolean initializing = false;

  public SeriesSelectionPanel(Consumer<String> runAction) {
    this.runAction = runAction;
    setLayout(new BorderLayout());
    setPreferredSize(new Dimension(PANEL_WIDTH, 100));
    buildSearchRow();
  }

  public void initializeTable(List<String> distinct,
                              List<GanttColumnCount> ganttColumns,
                              int showSeries) {
    Map<String, Double> countMap = buildCountMap(ganttColumns);
    double total = countMap.values().stream().mapToDouble(Double::doubleValue).sum();

    List<String> sorted = new ArrayList<>(distinct);
    sorted.sort((a, b) -> Double.compare(countMap.getOrDefault(b, 0.0), countMap.getOrDefault(a, 0.0)));

    String[] columnNames = {"Activity %", ColumnNames.NAME.getColName(), ColumnNames.PICK.getColName()};
    int nameId = 1;
    int checkBoxId = 2;

    if (tableScrollPane != null) {
      remove(tableScrollPane);
      tableScrollPane = null;
    }
    if (seriesSearch != null && !seriesSearch.getText().isEmpty()) {
      seriesSearch.setText("");
    }

    this.seriesSelectable = createTable(columnNames, checkBoxId);

    TableColumn colPercent = seriesSelectable.getJxTable().getColumnModel().getColumn(0);
    colPercent.setPreferredWidth(110);
    TableColumn colMetric = seriesSelectable.getJxTable().getColumnModel().getColumn(checkBoxId);
    colMetric.setMinWidth(40);
    colMetric.setMaxWidth(45);

    DefaultTableModel tableModel = seriesSelectable.getDefaultTableModel();
    tableModel.addTableModelListener(e -> {
      if (initializing
          || e.getType() != javax.swing.event.TableModelEvent.UPDATE
          || e.getColumn() != checkBoxId
          || e.getFirstRow() < 0) {
        return;
      }
      fireRunAction((String) tableModel.getValueAt(e.getFirstRow(), nameId));
    });

    initializing = true;
    try {
      seriesSelectable.setBlockRunAction(true);
      for (String seriesName : sorted) {
        double count = countMap.getOrDefault(seriesName, 0.0);
        double percent = total > 0 ? count / total * 100 : 0;
        tableModel.addRow(new Object[]{percent, seriesName, false});
      }
      for (int i = 0; i < Math.min(showSeries, sorted.size()); i++) {
        tableModel.setValueAt(true, i, checkBoxId);
      }
    } finally {
      seriesSelectable.setBlockRunAction(false);
      initializing = false;
    }

    RowPickActions.install(seriesSelectable, checkBoxId);

    this.tableScrollPane = seriesSelectable.getJScrollPane();
    add(tableScrollPane, BorderLayout.CENTER);

    tableScrollPane.setVisible(true);
    seriesSearch.setEnabled(true);

    revalidate();
    repaint();
  }

  private void fireRunAction(String name) {
    if (initializing || !actionQueued.compareAndSet(false, true)) {
      return;
    }
    javax.swing.SwingUtilities.invokeLater(() -> {
      actionQueued.set(false);
      runAction.accept(name);
    });
  }

  public void setLegendVisible(boolean visible) {
    if (tableScrollPane != null) {
      tableScrollPane.setVisible(visible);
    }
    seriesSearch.setEnabled(visible);
    revalidate();
    repaint();
  }

  private JXTableCase createTable(String[] columnNames, int checkBoxId) {
    JXTable jxTable = GUIHelper.getJXTable(10);
    DefaultTableModel model = new DefaultTableModel(columnNames, 0) {
      @Override
      public Class<?> getColumnClass(int columnIndex) {
        if (columnIndex == checkBoxId) {
          return Boolean.class;
        }
        if (columnIndex == 0) {
          return Double.class;
        }
        return String.class;
      }

      @Override
      public boolean isCellEditable(int row, int column) {
        return column == checkBoxId;
      }
    };
    jxTable.setModel(model);
    jxTable.setSortable(false);
    jxTable.setEditable(true);
    jxTable.getColumnModel().getColumn(0).setCellRenderer(new ActivityPercentRenderer());

    JScrollPane jScrollPane = GUIHelper.getJScrollPane(jxTable);

    return new JXTableCase(jxTable, model, jScrollPane);
  }

  private void buildSearchRow() {
    JPanel searchRowPanel = new JPanel(new BorderLayout(4, 0));

    seriesSearch = new JTextField();
    seriesSearch.setToolTipText("Search...");
    seriesSearch.getDocument().addDocumentListener(new DocumentListener() {
      @Override
      public void insertUpdate(DocumentEvent e) {
        updateSeriesFilter();
      }

      @Override
      public void removeUpdate(DocumentEvent e) {
        updateSeriesFilter();
      }

      @Override
      public void changedUpdate(DocumentEvent e) {
        updateSeriesFilter();
      }
    });

    searchRowPanel.add(seriesSearch, BorderLayout.CENTER);
    add(searchRowPanel, BorderLayout.NORTH);
  }

  private void updateSeriesFilter() {
    if (seriesSelectable == null) {
      return;
    }
    JXTable table = seriesSelectable.getJxTable();
    String searchText = seriesSearch.getText();
    if (searchText == null || searchText.isEmpty()) {
      table.setRowFilter(null);
    } else {
      try {
        table.setRowFilter(RowFilter.regexFilter("(?iu)" + searchText, 1));
      } catch (Exception e) {
        table.setRowFilter(RowFilter.regexFilter("$^", 1));
      }
    }
  }

  public JTextField getSeriesSearch() {
    return seriesSearch;
  }

  public JXTableCase getSeriesSelectable() {
    return seriesSelectable;
  }

  public boolean isBlockRunAction() {
    return blockRunAction;
  }

  public void setBlockRunAction(boolean blockRunAction) {
    this.blockRunAction = blockRunAction;
  }

  public JXTable getJxTable() {
    return seriesSelectable != null ? seriesSelectable.getJxTable() : null;
  }

  public List<String> getCheckBoxSelected() {
    List<String> selected = new ArrayList<>();
    if (seriesSelectable == null) {
      return selected;
    }
    DefaultTableModel model = seriesSelectable.getDefaultTableModel();
    for (int modelRow = 0; modelRow < model.getRowCount(); modelRow++) {
      if (Boolean.TRUE.equals(model.getValueAt(modelRow, 2))) {
        selected.add((String) model.getValueAt(modelRow, 1));
      }
    }
    return selected;
  }

  private Map<String, Double> buildCountMap(List<GanttColumnCount> ganttColumns) {
    Map<String, Double> countMap = new HashMap<>();
    if (ganttColumns == null) {
      return countMap;
    }
    for (GanttColumnCount column : ganttColumns) {
      if (column.getKey() == null || column.getGantt() == null) {
        continue;
      }
      double count = column.getGantt().values().stream().mapToDouble(Number::doubleValue).sum();
      countMap.merge(column.getKey(), count, Double::sum);
    }
    return countMap;
  }

  private static class ActivityPercentRenderer extends DefaultTableCellRenderer {
    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                   boolean hasFocus, int row, int column) {
      if (value instanceof Double d) {
        return new ActivityBarCell(d, isSelected);
      }
      return super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
    }
  }

  private static class ActivityBarCell extends JComponent {
    private final double percent;
    private final boolean isSelected;

    ActivityBarCell(double percent, boolean isSelected) {
      this.percent = percent;
      this.isSelected = isSelected;
      setPreferredSize(new Dimension(120, 20));
    }

    @Override
    protected void paintComponent(Graphics g) {
      int w = getWidth();
      int h = getHeight();
      g.setColor(isSelected ? Color.LIGHT_GRAY : Color.WHITE);
      g.fillRect(0, 0, w, h);
      double barWidth = Math.max(0, (percent / 100.0) * (w - 24));
      g.setColor(new Color(70, 130, 180));
      g.fillRect(6, h / 2 - 3, (int) barWidth, 6);
      String text = String.format("%.1f%%", percent);
      g.setFont(new Font("SansSerif", Font.PLAIN, 10));
      g.setColor(Color.BLACK);
      int textWidth = g.getFontMetrics().stringWidth(text);
      g.drawString(text, w - 6 - textWidth, h / 2 + 3);
    }
  }
}
