package ru.dimension.ui.state;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class AutoDetailConfigTest {

  @Test
  public void defaultsAreDisabledTest() {
    AutoDetailConfig config = new AutoDetailConfig();

    assertFalse(config.isDetailAuto());
    assertFalse(config.isAnyEnabled());
    assertSame(RawDisplayMode.TABLE, config.getRawDisplayMode());
  }

  @Test
  public void rawDisplayModeTest() {
    AutoDetailConfig config = new AutoDetailConfig();

    config.setRawDisplayMode(RawDisplayMode.AGGREGATED);
    assertSame(RawDisplayMode.AGGREGATED, config.getRawDisplayMode());

    config.setRawDisplayMode(null);
    assertSame(RawDisplayMode.TABLE, config.getRawDisplayMode());
  }

  @Test
  public void anyEnabledTest() {
    AutoDetailConfig config = new AutoDetailConfig();

    assertFalse(config.isAnyEnabled());

    config.setDetailAuto(true);
    assertTrue(config.isAnyEnabled());
  }

  @Test
  public void togglesTest() {
    AutoDetailConfig config = new AutoDetailConfig();

    config.setDetailAuto(true);
    assertTrue(config.isDetailAuto());
  }

  @Test
  public void uiStateStoreTest() {
    ChartKey key = new ChartKey(null, null);

    assertNull(UIState.INSTANCE.getAutoDetailConfig(key));

    AutoDetailConfig created = UIState.INSTANCE.getOrCreateAutoDetailConfig(key);
    created.setDetailAuto(true);
    assertSame(created, UIState.INSTANCE.getAutoDetailConfig(key));
    assertTrue(UIState.INSTANCE.getAutoDetailConfig(key).isDetailAuto());

    UIState.INSTANCE.removeChartState(key);
    assertNull(UIState.INSTANCE.getAutoDetailConfig(key));
  }
}
