package ru.dimension.ui.helper;

import java.util.List;
import lombok.extern.log4j.Log4j2;
import ru.dimension.di.ServiceLocator;
import ru.dimension.ui.manager.ConfigurationManager;
import ru.dimension.ui.model.config.ChartUISettings;
import ru.dimension.ui.model.config.UISettings;

@Log4j2
public final class ChartSettingsHelper {

  private ChartSettingsHelper() {
  }

  public static ChartUISettings loadChartUISettings() {
    try {
      List<UISettings> settingsList = ServiceLocator.get(ConfigurationManager.class)
          .getConfigList(UISettings.class);
      if (!settingsList.isEmpty() && settingsList.getFirst().getChartSettings() != null) {
        return settingsList.getFirst().getChartSettings();
      }
    } catch (Exception e) {
      log.warn("Could not load UI settings for chart, defaults will be used", e);
    }
    return new ChartUISettings();
  }
}
