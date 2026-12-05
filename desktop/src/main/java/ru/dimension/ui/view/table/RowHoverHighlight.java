package ru.dimension.ui.view.table;

import java.awt.Color;
import java.awt.Point;
import javax.swing.SwingUtilities;
import javax.swing.event.TableModelEvent;
import org.jdesktop.swingx.JXTable;
import org.jdesktop.swingx.decorator.ColorHighlighter;
import org.jdesktop.swingx.decorator.ComponentAdapter;
import ru.dimension.tt.model.TTTableModel;

public final class RowHoverHighlight<T> {

  private final JXTable table;
  private final TTTableModel<T> model;
  private T hoveredRow;

  public RowHoverHighlight(JXTable table, Color hoverColor) {
    this.table = table;
    this.model = (TTTableModel<T>) table.getModel();
    table.addHighlighter(new ColorHighlighter(
        (renderer, adapter) -> !adapter.isSelected() && isHovered(adapter),
        hoverColor, null));
    model.addTableModelListener(this::onModelChanged);
  }

  public void setHoveredRow(T row) {
    if (row == hoveredRow) {
      return;
    }
    hoveredRow = row;
    table.repaint();
  }

  private boolean isHovered(ComponentAdapter adapter) {
    if (hoveredRow == null) {
      return false;
    }
    int modelRow = adapter.convertRowIndexToModel(adapter.row);
    if (modelRow < 0 || modelRow >= model.getRowCount()) {
      return false;
    }
    return model.itemAt(modelRow) == hoveredRow;
  }

  private void onModelChanged(TableModelEvent e) {
    boolean fullRefresh = e.getType() == TableModelEvent.INSERT
        || e.getType() == TableModelEvent.DELETE
        || e.getFirstRow() < 0
        || e.getLastRow() >= model.getRowCount();
    if (fullRefresh) {
      SwingUtilities.invokeLater(this::refreshHoverFromMouse);
    }
  }

  private void refreshHoverFromMouse() {
    Point point = table.getMousePosition();
    T row = null;
    if (point != null) {
      int viewRow = table.rowAtPoint(point);
      if (viewRow >= 0) {
        int modelRow = table.convertRowIndexToModel(viewRow);
        if (modelRow >= 0 && modelRow < model.getRowCount()) {
          row = model.itemAt(modelRow);
        }
      }
    }
    setHoveredRow(row);
  }
}
