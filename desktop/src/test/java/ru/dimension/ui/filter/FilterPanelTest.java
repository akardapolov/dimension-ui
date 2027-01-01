package ru.dimension.ui.filter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import javax.swing.BoxLayout;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.component.broker.MessageBroker.Component;
import ru.dimension.ui.component.panel.popup.filter.FilterPanel;

public class FilterPanelTest {

  @Test
  public void activeFilterIndicatorFollowsSyncedFilters() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      FilterPanel panel = new FilterPanel(Component.DASHBOARD);
      assertFalse(panel.getFilterActiveIndicator().isVisible());

      CProfile profile = new CProfile().setColId(1).setColName("STATUS");
      panel.syncActiveFilters(Map.of(profile, new LinkedHashSet<>(List.of("a"))));
      assertTrue(panel.getFilterActiveIndicator().isVisible());

      panel.syncActiveFilters(Map.of());
      assertFalse(panel.getFilterActiveIndicator().isVisible());
    });
  }

  @Test
  public void indicatorIsPlacedToTheRightOfFilterButton() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      FilterPanel panel = new FilterPanel(Component.DASHBOARD);
      CProfile profile = new CProfile().setColId(1).setColName("STATUS");
      panel.syncActiveFilters(Map.of(profile, new LinkedHashSet<>(List.of("a"))));
      panel.setSize(400, 30);
      panel.doLayout();

      assertTrue(panel.getLayout() instanceof BoxLayout);
      assertTrue(panel.getFilterActiveIndicator().getX()
                     >= panel.getButton().getX() + panel.getButton().getWidth());
      assertFalse(panel.getFilterActiveIndicator().getBounds()
                      .intersects(panel.getButton().getBounds()));
    });
  }
}
