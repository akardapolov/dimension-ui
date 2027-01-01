package ru.dimension.ui.view.detail;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Dimension;
import java.util.List;
import java.util.Map;
import javax.swing.JScrollPane;
import javax.swing.table.DefaultTableModel;
import org.jdesktop.swingx.JXTable;
import org.junit.jupiter.api.Test;
import ru.dimension.db.model.output.GanttColumnCount;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.model.gantt.DrawingScale;
import ru.dimension.ui.model.info.TableInfo;

class GanttPivotScrollPanePreferredSizeTest {

  @Test
  void preferredWidthDoesNotFollowWidePivotColumns() {
    CProfile profile = new CProfile(0, 0, "COLUMN_0", "VARCHAR", 0, null);

    GanttPivotCommon panel = new GanttPivotCommon(new TableInfo(), profile, 0, 0, Map.of()) {
      @Override
      protected JXTable loadGantt(CProfile firstLevelGroupBy,
                                  List<GanttColumnCount> ganttColumnList,
                                  Map<String, Color> seriesColorMap,
                                  DrawingScale drawingScale,
                                  int visibleRowCount,
                                  int rowHeightForJTable) {
        return null;
      }

      @Override
      protected void initUI() {
      }
    };

    DefaultTableModel model = new DefaultTableModel();
    for (int i = 0; i < 200; i++) {
      model.addColumn("COLUMN_" + i);
    }
    model.addRow(new Object[200]);

    JXTable table = new JXTable(model);
    JScrollPane scrollPane = panel.getJScrollPane(table);

    Dimension preferred = scrollPane.getPreferredSize();

    assertTrue(preferred.width <= 400, "preferred width must not grow with pivot columns: " + preferred.width);
  }
}
