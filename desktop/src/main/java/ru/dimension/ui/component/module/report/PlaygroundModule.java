package ru.dimension.ui.component.module.report;

import jakarta.inject.Inject;
import java.util.List;
import lombok.Getter;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.ui.bus.EventBus;
import ru.dimension.ui.component.broker.MessageBroker.Component;
import ru.dimension.ui.component.module.factory.MetricColumnPanelFactory;
import ru.dimension.ui.component.module.report.playground.PlaygroundModel;
import ru.dimension.ui.component.module.report.playground.PlaygroundPresenter;
import ru.dimension.ui.component.module.report.playground.PlaygroundView;
import ru.dimension.ui.helper.FilesHelper;
import ru.dimension.ui.manager.ConfigurationManager;
import ru.dimension.ui.manager.ProfileManager;
import ru.dimension.ui.manager.ReportManager;
import ru.dimension.ui.model.config.ModelNavigationMode;
import ru.dimension.ui.model.config.UISettings;
import ru.dimension.ui.router.event.EventDispatcher;

@Log4j2
public class PlaygroundModule {

  private final PlaygroundModel model;
  @Getter
  private final PlaygroundView view;
  @Getter
  private final PlaygroundPresenter presenter;

  @Inject
  public PlaygroundModule(ProfileManager profileManager,
                          ConfigurationManager configurationManager,
                          ReportManager reportManager,
                          FilesHelper filesHelper,
                          EventBus eventBus,
                          EventDispatcher eventDispatcher,
                          DStore dStore,
                          MetricColumnPanelFactory metricColumnPanelFactory) {
    Component component = Component.PLAYGROUND;
    this.model = new PlaygroundModel(component,
                                     profileManager,
                                     configurationManager,
                                     reportManager,
                                     filesHelper,
                                     dStore);
    this.view = new PlaygroundView(model, resolveNavigationMode(configurationManager));
    this.presenter = new PlaygroundPresenter(model, view, eventBus, eventDispatcher, metricColumnPanelFactory);
  }

  private static ModelNavigationMode resolveNavigationMode(ConfigurationManager configurationManager) {
    try {
      List<UISettings> list = configurationManager.getConfigList(UISettings.class);
      if (!list.isEmpty()) {
        return list.get(0).getPlaygroundModelNavigationMode();
      }
    } catch (Exception e) {
      log.warn("Failed to read UI settings, using default navigation mode", e);
    }
    return ModelNavigationMode.TREE;
  }
}
