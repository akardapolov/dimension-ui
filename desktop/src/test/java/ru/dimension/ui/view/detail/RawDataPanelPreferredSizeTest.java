package ru.dimension.ui.view.detail;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.model.info.TableInfo;

class RawDataPanelPreferredSizeTest {

  @Test
  void preferredWidthDoesNotFollowWideTableColumns() {
    List<CProfile> profiles = new ArrayList<>();
    for (int i = 0; i < 300; i++) {
      profiles.add(new CProfile(i, i, "COLUMN_" + i, "VARCHAR", 0, null));
    }

    TableInfo tableInfo = new TableInfo();
    tableInfo.setCProfiles(profiles);

    RawDataPanelCommon panel = new RawDataPanelCommon(tableInfo, profiles.get(0), false) {
      @Override
      protected void loadResultSet(String tableName, long begin, long end) {
      }

      @Override
      protected void loadRawData(String tableName, long begin, long end) {
      }
    };

    Dimension preferred = panel.getPreferredSize();

    assertTrue(preferred.width <= 400, "preferred width must not grow with table columns: " + preferred.width);
  }
}
