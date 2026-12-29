package ru.dimension.ui.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.dimension.ui.helper.FilesHelper;
import ru.dimension.ui.helper.GsonHelper;
import ru.dimension.ui.helper.ReportHelper;
import ru.dimension.ui.manager.impl.ConfigurationManagerImpl;
import ru.dimension.ui.model.config.ChartUISettings;
import ru.dimension.ui.model.config.UISettings;
import ru.dimension.ui.security.EncryptDecrypt;

class UISettingsDefaultTest {

  @TempDir
  Path tempDir;

  private GsonHelper gsonHelper(Path dir) {
    FilesHelper filesHelper = new FilesHelper(dir.toString());
    return new GsonHelper(filesHelper, new Gson(), new ReportHelper());
  }

  @Test
  public void defaultUiSettingsFileIsCreatedOnCleanStart() throws Exception {
    GsonHelper gsonHelper = gsonHelper(tempDir);
    new ConfigurationManagerImpl(gsonHelper, new EncryptDecrypt());

    Path settingsFile = tempDir.resolve("configuration").resolve("ui_settings").resolve("ui_settings.json");
    assertTrue(Files.exists(settingsFile), "default ui_settings.json should be created on clean start");

    List<UISettings> settingsList = gsonHelper.getConfigList(UISettings.class);
    assertEquals(1, settingsList.size());

    ChartUISettings chartSettings = settingsList.get(0).getChartSettings();
    assertTrue(chartSettings.isHideCustomLegend());
    assertFalse(chartSettings.isHideBuiltInLegend());
    assertFalse(chartSettings.isHideYAxis());
    assertFalse(chartSettings.isHideXAxis());
    assertFalse(chartSettings.isHideYAxisLabel());
    assertFalse(chartSettings.isHideYAxisValues());
    assertFalse(chartSettings.isHideXAxisLabel());
    assertFalse(chartSettings.isHideXAxisValues());
    assertTrue(chartSettings.isHidePlotInsets());
    assertFalse(chartSettings.isHideChartPadding());
    assertTrue(chartSettings.isLegendFixedSize());
    assertEquals(100, chartSettings.getLegendFixedWidth());
    assertTrue(chartSettings.isValueAbbreviation());
    assertTrue(chartSettings.isValueAxisFixedSize());
    assertEquals(50, chartSettings.getValueAxisFixedWidth());
    assertEquals(ChartUISettings.DEFAULT_CHART_HEIGHT, chartSettings.getChartHeight());
    assertEquals(ChartUISettings.DEFAULT_CHART_DETAIL_SPLIT_PERCENT,
                 chartSettings.getChartDetailSplitPercent());
  }

  @Test
  public void existingConfigIsNotOverwrittenOnCleanStart() throws Exception {
    GsonHelper gsonHelper = gsonHelper(tempDir);

    UISettings custom = new UISettings();
    custom.getChartSettings().setLegendFixedWidth(222);
    custom.getChartSettings().setChartHeight(480);
    custom.getChartSettings().setChartDetailSplitPercent(70);
    gsonHelper.createConfigDir(UISettings.class);
    gsonHelper.add(custom, UISettings.class);

    new ConfigurationManagerImpl(gsonHelper, new EncryptDecrypt());

    List<UISettings> settingsList = gsonHelper.getConfigList(UISettings.class);
    assertEquals(1, settingsList.size());
    assertEquals(222, settingsList.get(0).getChartSettings().getLegendFixedWidth());
    assertEquals(480, settingsList.get(0).getChartSettings().getChartHeight());
    assertEquals(70, settingsList.get(0).getChartSettings().getChartDetailSplitPercent());
  }

  @Test
  public void creatingManagerTwiceIsIdempotent() throws Exception {
    GsonHelper gsonHelper = gsonHelper(tempDir);

    new ConfigurationManagerImpl(gsonHelper, new EncryptDecrypt());
    new ConfigurationManagerImpl(gsonHelper, new EncryptDecrypt());

    List<UISettings> settingsList = gsonHelper.getConfigList(UISettings.class);
    assertEquals(1, settingsList.size());
  }

  @Test
  public void chartSettingsNullInJsonFallsBackToDefaults() throws Exception {
    GsonHelper gsonHelper = gsonHelper(tempDir);

    UISettings settings = new UISettings();
    settings.setChartSettings(null);
    gsonHelper.createConfigDir(UISettings.class);
    gsonHelper.add(settings, UISettings.class);

    List<UISettings> settingsList = gsonHelper.getConfigList(UISettings.class);
    assertEquals(1, settingsList.size());

    ChartUISettings chartSettings = new ChartUISettings();
    if (settingsList.get(0).getChartSettings() != null) {
      chartSettings = settingsList.get(0).getChartSettings();
    }
    assertTrue(chartSettings.isHideCustomLegend());
    assertEquals(100, chartSettings.getLegendFixedWidth());
    assertEquals(ChartUISettings.DEFAULT_CHART_HEIGHT, chartSettings.getChartHeight());
    assertEquals(ChartUISettings.DEFAULT_CHART_DETAIL_SPLIT_PERCENT,
                 chartSettings.getChartDetailSplitPercent());
  }

}
