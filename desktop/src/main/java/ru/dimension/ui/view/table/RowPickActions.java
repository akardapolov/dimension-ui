package ru.dimension.ui.view.table;

import java.awt.Color;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Function;
import javax.swing.DefaultCellEditor;
import javax.swing.JCheckBox;
import javax.swing.SwingUtilities;
import javax.swing.table.TableCellEditor;
import org.jdesktop.swingx.JXTable;
import ru.dimension.tt.swing.TTTable;
import ru.dimension.tt.swing.event.RowActions;
import ru.dimension.tt.swing.event.RowEvent;
import ru.dimension.tt.swing.event.RowEventSupport;
import ru.dimension.ui.laf.LaF;
import ru.dimension.ui.laf.LafColorGroup;
import ru.dimension.ui.model.table.JXTableCase;

public final class RowPickActions {

  private RowPickActions() {
  }

  public static <T> void install(TTTable<T, JXTable> tt, Function<T, Boolean> pickGetter) {
    install(tt, "pick", pickGetter);
  }

  public static <T> void install(TTTable<T, JXTable> tt, String pickColumn, Function<T, Boolean> pickGetter) {
    if (tt == null || pickGetter == null) return;

    RowHoverHighlight<T> hoverHighlight = new RowHoverHighlight<>(
        tt.table(),
        hoverColor());

    RowActions<T> rowActions = RowActions.<T>builder()
        .onHover((row, entered) -> hoverHighlight.setHoveredRow(entered ? row : null))
        .onClick(event -> togglePick(tt, event, pickColumn, pickGetter))
        .build();

    RowEventSupport.install(tt.table(), tt.model(), rowActions);
  }

  public static void install(JXTableCase tableCase, int pickColumn) {
    if (tableCase == null) return;
    install(tableCase.getJxTable(), pickColumn);
  }

  public static void install(JXTable table, int pickColumn) {
    if (table == null || pickColumn < 0) return;

    new RowIndexHoverHighlight(table, hoverColor());

    table.addMouseListener(new MouseAdapter() {
      @Override
      public void mouseClicked(MouseEvent e) {
        if (!table.isEnabled()) return;
        if (!SwingUtilities.isLeftMouseButton(e) || e.getClickCount() != 1) return;
        int viewRow = table.rowAtPoint(e.getPoint());
        if (viewRow < 0) return;
        if (isPickColumnClick(table, e.getPoint(), pickColumn)) return;
        int modelRow = table.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= table.getModel().getRowCount()) return;
        Object value = table.getModel().getValueAt(modelRow, pickColumn);
        if (value instanceof Boolean) {
          table.getModel().setValueAt(!(Boolean) value, modelRow, pickColumn);
        }
      }
    });
  }

  public static void installViaCellEditor(JXTable table, int pickColumn) {
    if (table == null || pickColumn < 0) return;

    new RowIndexHoverHighlight(table, hoverColor());

    table.addMouseListener(new MouseAdapter() {
      @Override
      public void mouseClicked(MouseEvent e) {
        if (!table.isEnabled()) return;
        if (!SwingUtilities.isLeftMouseButton(e) || e.getClickCount() != 1) return;
        int viewRow = table.rowAtPoint(e.getPoint());
        if (viewRow < 0) return;
        int pickViewColumn = table.convertColumnIndexToView(pickColumn);
        if (pickViewColumn < 0 || table.columnAtPoint(e.getPoint()) == pickViewColumn) return;
        table.setRowSelectionInterval(viewRow, viewRow);
        if (!table.editCellAt(viewRow, pickViewColumn)) return;
        TableCellEditor editor = table.getCellEditor();
        if (editor instanceof DefaultCellEditor cellEditor
            && cellEditor.getComponent() instanceof JCheckBox checkBox) {
          checkBox.setSelected(!checkBox.isSelected());
          editor.stopCellEditing();
        } else {
          editor.cancelCellEditing();
        }
      }
    });
  }

  private static Color hoverColor() {
    return LaF.getBackgroundColor(LafColorGroup.TABLE_ROW_HOVER_PICK, LaF.getLafType());
  }

  private static boolean isPickColumnClick(JXTable table, Point point, int pickColumn) {
    int pickViewColumn = table.convertColumnIndexToView(pickColumn);
    return pickViewColumn >= 0 && table.columnAtPoint(point) == pickViewColumn;
  }

  private static <T> void togglePick(TTTable<T, JXTable> tt, RowEvent<T> event, String pickColumn, Function<T, Boolean> pickGetter) {
    if (!event.hasMouseEvent()) return;
    int pickModelIndex = tt.model().schema().modelIndexOf(pickColumn);
    if (pickModelIndex < 0) return;
    int pickViewIndex = tt.table().convertColumnIndexToView(pickModelIndex);
    if (pickViewIndex >= 0 && tt.table().columnAtPoint(event.mouseEvent().getPoint()) == pickViewIndex) {
      return;
    }
    T row = event.row();
    if (row == null) return;
    tt.model().setValueAt(!pickGetter.apply(row), event.modelRowIndex(), pickModelIndex);
  }
}
