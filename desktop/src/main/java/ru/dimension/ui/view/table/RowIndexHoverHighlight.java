package ru.dimension.ui.view.table;

import java.awt.Color;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import javax.swing.SwingUtilities;
import javax.swing.event.TableModelEvent;
import org.jdesktop.swingx.JXTable;
import org.jdesktop.swingx.decorator.ColorHighlighter;
import org.jdesktop.swingx.decorator.ComponentAdapter;

public final class RowIndexHoverHighlight {

  private final JXTable table;
  private int hoveredModelRow = -1;

  public RowIndexHoverHighlight(JXTable table, Color hoverColor) {
    this.table = table;
    table.addHighlighter(new ColorHighlighter(
        (renderer, adapter) -> !adapter.isSelected() && isHovered(adapter),
        hoverColor, null));
    table.addMouseMotionListener(new MouseMotionAdapter() {
      @Override
      public void mouseMoved(MouseEvent e) {
        setHoveredRow(viewToModelRow(table.rowAtPoint(e.getPoint())));
      }
    });
    table.addMouseListener(new MouseAdapter() {
      @Override
      public void mouseExited(MouseEvent e) {
        setHoveredRow(-1);
      }
    });
    table.getModel().addTableModelListener(this::onModelChanged);
  }

  private void setHoveredRow(int modelRow) {
    if (modelRow == hoveredModelRow) {
      return;
    }
    hoveredModelRow = modelRow;
    table.repaint();
  }

  private boolean isHovered(ComponentAdapter adapter) {
    return hoveredModelRow >= 0 && adapter.convertRowIndexToModel(adapter.row) == hoveredModelRow;
  }

  private int viewToModelRow(int viewRow) {
    if (viewRow < 0) {
      return -1;
    }
    int modelRow = table.convertRowIndexToModel(viewRow);
    return modelRow >= 0 && modelRow < table.getModel().getRowCount() ? modelRow : -1;
  }

  private void onModelChanged(TableModelEvent e) {
    boolean fullRefresh = e.getType() == TableModelEvent.INSERT
        || e.getType() == TableModelEvent.DELETE
        || e.getFirstRow() < 0
        || e.getLastRow() >= table.getModel().getRowCount();
    if (fullRefresh) {
      SwingUtilities.invokeLater(this::refreshHoverFromMouse);
    }
  }

  private void refreshHoverFromMouse() {
    Point point = table.getMousePosition();
    setHoveredRow(point != null ? viewToModelRow(table.rowAtPoint(point)) : -1);
  }
}
