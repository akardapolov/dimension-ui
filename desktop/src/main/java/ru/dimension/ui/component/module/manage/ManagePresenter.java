package ru.dimension.ui.component.module.manage;

import static ru.dimension.ui.model.sql.GatherDataMode.BY_CLIENT_HTTP;
import static ru.dimension.ui.model.sql.GatherDataMode.BY_CLIENT_JDBC;
import static ru.dimension.ui.model.sql.GatherDataMode.BY_CLIENT_JMX;
import static ru.dimension.ui.model.sql.GatherDataMode.BY_CLIENT_OS;
import static ru.dimension.ui.model.sql.GatherDataMode.BY_SERVER_JDBC;

import jakarta.inject.Inject;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.Connection;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.di.Assisted;
import ru.dimension.ui.bus.EventBus;
import ru.dimension.ui.bus.event.UpdateMetadataColumnsEvent;
import ru.dimension.ui.collector.Collector;
import ru.dimension.ui.collector.collect.prometheus.ExporterParser;
import ru.dimension.ui.collector.http.HttpResponseFetcher;
import ru.dimension.ui.component.broker.Message;
import ru.dimension.ui.component.broker.MessageAction;
import ru.dimension.ui.component.broker.MessageBroker;
import ru.dimension.ui.component.module.PreviewModule;
import ru.dimension.ui.component.module.factory.PreviewModuleFactory;
import ru.dimension.ui.component.module.preview.spi.PreviewMode;
import ru.dimension.ui.exception.NotFoundException;
import ru.dimension.ui.executor.TaskExecutor;
import ru.dimension.ui.executor.TaskExecutorPool;
import ru.dimension.ui.helper.DialogHelper;
import ru.dimension.ui.manager.ConnectionPoolManager;
import ru.dimension.ui.manager.ProfileManager;
import ru.dimension.ui.model.ActionName;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.RunStatus;
import ru.dimension.ui.model.info.ConnectionInfo;
import ru.dimension.ui.model.info.ProfileInfo;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.model.info.TaskInfo;
import ru.dimension.ui.model.view.ProgressbarState;
import ru.dimension.ui.router.event.EventDispatcher;
import ru.dimension.ui.security.EncryptDecrypt;
import ru.dimension.ui.state.SqlQueryState;

@Log4j2
public class ManagePresenter implements ActionListener, MessageAction {
  private static final String NO_PROFILE_TOOLTIP = "Select a profile first";

  private final MessageBroker.Component component;

  private final ManageView view;
  private final EventDispatcher eventDispatcher;
  private final EventBus eventBus;
  private final ProfileManager profileManager;
  private final TaskExecutorPool taskExecutorPool;
  private final ConnectionPoolManager connectionPoolManager;
  private final Collector collector;
  private final SqlQueryState sqlQueryState;
  private final HttpResponseFetcher httpResponseFetcher;
  private final EncryptDecrypt encryptDecrypt;
  private final DStore dStore;
  private final ExporterParser exporterParser;

  private final ScheduledExecutorService executorService = new ScheduledThreadPoolExecutor(1, r -> {
    Thread t = new Thread(r, "manage-presenter");
    t.setDaemon(true);
    return t;
  });

  // Variable 'key' is updated from the UI thread (MessageBroker)
  private ProfileTaskQueryKey key = new ProfileTaskQueryKey();
  private boolean profileSelected = false;

  private final PreviewModuleFactory previewModuleFactory;
  private PreviewModule previewModule;

  @Inject
  public ManagePresenter(@Assisted MessageBroker.Component component,
                         @Assisted ManageView view,
                         PreviewModuleFactory previewModuleFactory,
                         EventDispatcher eventDispatcher,
                         EventBus eventBus,
                         ProfileManager profileManager,
                         TaskExecutorPool taskExecutorPool,
                         ConnectionPoolManager connectionPoolManager,
                         HttpResponseFetcher httpResponseFetcher,
                         SqlQueryState sqlQueryState,
                         Collector collector,
                         EncryptDecrypt encryptDecrypt,
                          ExporterParser exporterParser,
                         DStore dStore) {
    this.component = component;
    this.view = view;
    this.previewModuleFactory = previewModuleFactory;

    this.eventDispatcher = eventDispatcher;
    this.eventBus = eventBus;
    this.profileManager = profileManager;
    this.taskExecutorPool = taskExecutorPool;
    this.connectionPoolManager = connectionPoolManager;
    this.collector = collector;
    this.sqlQueryState = sqlQueryState;
    this.httpResponseFetcher = httpResponseFetcher;
    this.encryptDecrypt = encryptDecrypt;
    this.exporterParser = exporterParser;
    this.dStore = dStore;

    setupListeners();
    disableActionButtons();
  }

  private void setupListeners() {
    view.getProfileActionPanel().getStart().addActionListener(this);
    view.getProfileActionPanel().getStop().addActionListener(this);
    view.getProfileActionPanel().getPreview().addActionListener(this);
  }

  private void disableActionButtons() {
    SwingUtilities.invokeLater(() -> {
      JButton startBtn = view.getProfileActionPanel().getStart();
      JButton stopBtn = view.getProfileActionPanel().getStop();
      JButton previewBtn = view.getProfileActionPanel().getPreview();

      startBtn.setEnabled(false);
      stopBtn.setEnabled(false);
      previewBtn.setEnabled(false);

      startBtn.setToolTipText(NO_PROFILE_TOOLTIP);
      stopBtn.setToolTipText(NO_PROFILE_TOOLTIP);
      previewBtn.setToolTipText(NO_PROFILE_TOOLTIP);
    });
  }

  private void enableActionButtons() {
    SwingUtilities.invokeLater(() -> {
      JButton startBtn = view.getProfileActionPanel().getStart();
      JButton stopBtn = view.getProfileActionPanel().getStop();
      JButton previewBtn = view.getProfileActionPanel().getPreview();

      startBtn.setEnabled(true);
      stopBtn.setEnabled(true);
      previewBtn.setEnabled(true);

      startBtn.setToolTipText(null);
      stopBtn.setToolTipText(null);
      previewBtn.setToolTipText(null);
    });
  }

  @Override
  public void actionPerformed(ActionEvent e) {
    if (!profileSelected) {
      log.warn("No profile selected, ignoring button action");
      return;
    }

    JButton button = (JButton) e.getSource();
    String actionName = button.getActionCommand();

    submitAction(actionName, this.key);

    log.info("Button {} has fired..", actionName);
  }

  private void submitAction(String actionName, ProfileTaskQueryKey capturedKey) {
    executorService.submit(() -> {
      eventDispatcher.fireProgressbarVisible(ProgressbarState.SHOW);
      try {
        actionPerformed(actionName, capturedKey);
      } catch (Exception exception) {
        log.catching(exception);
        setProfileStatusJLabel(capturedKey);

        ActionName actionNameMessage = ActionName.START;
        if (ActionName.STOP.name().equals(actionName)) {
          actionNameMessage = ActionName.STOP;
        }

        String title = "Error for " + actionNameMessage.name() + " action";
        SwingUtilities.invokeLater(() ->
                                       DialogHelper.showErrorDialog(null, exception.getMessage(), title, exception));
      } finally {
        eventDispatcher.fireProgressbarVisible(ProgressbarState.HIDE);
      }
    });
  }

  private void actionPerformed(String actionName, ProfileTaskQueryKey key) {
    if (ActionName.START.name().equals(actionName)) {
      boolean alreadyRunning = taskExecutorPool.hasProfile(key.getProfileId());
      if (alreadyRunning) {
        log.warn("Profile {} is already running, ignoring start", key.getProfileId());
        setProfileStatusJLabel(key);
        return;
      }

      profileManager.setProfileInfoStatusById(key.getProfileId(), RunStatus.RUNNING);
      eventDispatcher.fireOnStartOnWorkspaceProfileView(key.getProfileId());

      profileManager.getProfileInfoById(key.getProfileId())
          .getTaskInfoList()
          .forEach(taskId -> {
            TaskInfo taskInfo = profileManager.getTaskInfoById(taskId);
            ConnectionInfo connectionInfo = profileManager.getConnectionInfoById(taskInfo.getConnectionId());

            List<QueryInfo> queryInfoList = profileManager.getQueryInfoList().stream()
                .filter(f -> taskInfo.getQueryInfoList().stream().anyMatch(qId -> qId == f.getId()))
                .toList();

            List<TableInfo> tableInfoList = profileManager.getTableInfoList().stream()
                .filter(f -> queryInfoList.stream().anyMatch(qId -> qId.getName().equalsIgnoreCase(f.getTableName())))
                .toList();

            queryInfoList.forEach(queryInfo -> {
              queryInfo.setDbType(connectionInfo.getDbType());

              ProfileTaskQueryKey profileTaskQueryKey = new ProfileTaskQueryKey(key.getProfileId(), taskId, queryInfo.getId());

              try {
                TableInfo tableInfo = tableInfoList
                    .stream()
                    .filter(f -> f.getTableName().equals(queryInfo.getName())).findAny()
                    .orElseThrow(() -> new NotFoundException("Table not found by name: " + queryInfo.getName()));

                if (BY_CLIENT_JDBC.equals(queryInfo.getGatherDataMode())
                    || BY_SERVER_JDBC.equals(queryInfo.getGatherDataMode())) {
                  try (Connection connection = connectionPoolManager.getConnection(connectionInfo)) {
                    collector.fillMetadataJdbc(profileTaskQueryKey, queryInfo, tableInfo, connection);
                  }
                } else if (BY_CLIENT_HTTP.equals(queryInfo.getGatherDataMode())) {
                  collector.fillMetadataHttp(connectionInfo, queryInfo, tableInfo);

                  long lastTimestampLocalDb = dStore.getLast(tableInfo.getTableName(), Long.MIN_VALUE, Long.MIN_VALUE);

                  if (lastTimestampLocalDb == 0) {
                    lastTimestampLocalDb = System.currentTimeMillis();
                  }
                  sqlQueryState.initializeLastTimestamp(profileTaskQueryKey, lastTimestampLocalDb);
                } else if (BY_CLIENT_JMX.equals(queryInfo.getGatherDataMode())) {
                  collector.fillMetadataJmx(connectionInfo, queryInfo, tableInfo);

                  long lastTimestampLocalDb = dStore.getLast(tableInfo.getTableName(), Long.MIN_VALUE, Long.MIN_VALUE);

                  if (lastTimestampLocalDb == 0) {
                    lastTimestampLocalDb = System.currentTimeMillis();
                  }
                  sqlQueryState.initializeLastTimestamp(profileTaskQueryKey, lastTimestampLocalDb);
                } else if (BY_CLIENT_OS.equals(queryInfo.getGatherDataMode())) {
                  collector.fillMetadataOs(connectionInfo, queryInfo, tableInfo);

                  long lastTimestampLocalDb = dStore.getLast(tableInfo.getTableName(), Long.MIN_VALUE, Long.MIN_VALUE);

                  if (lastTimestampLocalDb == 0) {
                    lastTimestampLocalDb = System.currentTimeMillis();
                  }
                  sqlQueryState.initializeLastTimestamp(profileTaskQueryKey, lastTimestampLocalDb);
                }

                profileManager.updateQuery(queryInfo);
                profileManager.updateTable(tableInfo);

                eventBus.publish(new UpdateMetadataColumnsEvent(
                    queryInfo.getId(),
                    queryInfo.getName(),
                    tableInfo.getCProfiles() != null ? tableInfo.getCProfiles() : List.of()));
              } catch (Exception e) {
                profileManager.setProfileInfoStatusById(key.getProfileId(), RunStatus.NOT_RUNNING);
                sqlQueryState.clear(profileTaskQueryKey);
                eventDispatcher.fireOnStopOnWorkspaceProfileView(key.getProfileId());
                throw new RuntimeException(e);
              }
            });
          });

      profileManager.getProfileInfoById(key.getProfileId())
          .getTaskInfoList()
          .forEach(taskId -> {
            TaskInfo taskInfo = profileManager.getTaskInfoById(taskId);

            List<QueryInfo> queryInfoList = profileManager.getQueryInfoList().stream()
                .filter(f -> taskInfo.getQueryInfoList().stream().anyMatch(qId -> qId == f.getId()))
                .toList();

            List<TableInfo> tableInfoList = profileManager.getTableInfoList().stream()
                .filter(f -> queryInfoList.stream().anyMatch(qId -> qId.getName().equalsIgnoreCase(f.getTableName())))
                .toList();

            queryInfoList.forEach(queryInfo -> {

              TableInfo tableInfo = tableInfoList
                  .stream()
                  .filter(f -> f.getTableName().equals(queryInfo.getName())).findAny()
                  .orElseThrow(() -> new NotFoundException("Table info not found.."));

              tableInfo.getSProfile().getCsTypeMap()
                  .entrySet()
                  .stream()
                  .filter(f -> f.getValue().isTimeStamp())
                  .findAny()
                  .ifPresentOrElse(csTypeEntry -> log.info("Found timestamp field: {}", csTypeEntry.getKey()),
                                   () -> {
                                     profileManager.setProfileInfoStatusById(key.getProfileId(), RunStatus.NOT_RUNNING);
                                     eventDispatcher.fireOnStopOnWorkspaceProfileView(key.getProfileId());
                                     throw new NotFoundException(
                                         "Not found timestamp field for query: " + queryInfo.getName());
                                   });

              if (tableInfo.getSProfile().getCsTypeMap().isEmpty()) {
                profileManager.setProfileInfoStatusById(key.getProfileId(), RunStatus.NOT_RUNNING);
                eventDispatcher.fireOnStopOnWorkspaceProfileView(key.getProfileId());

                throw new NotFoundException("Metadata for query: " + queryInfo.getName() + " not found..");
              }
            });
          });

      ProfileInfo profileInfo = profileManager.getProfileInfoById(key.getProfileId());

      try {
        profileInfo.getTaskInfoList()
            .forEach(taskId -> {
              TaskInfo taskInfo = profileManager.getTaskInfoById(taskId);
              ConnectionInfo connectionInfo = profileManager.getConnectionInfoById(taskInfo.getConnectionId());

              List<QueryInfo> queryInfoList = profileManager.getQueryInfoList().stream()
                  .filter(f -> taskInfo.getQueryInfoList().stream().anyMatch(qId -> qId == f.getId()))
                  .toList();

              List<TableInfo> tableInfoList = profileManager.getTableInfoList().stream()
                  .filter(f -> queryInfoList.stream().anyMatch(qId -> qId.getName().equalsIgnoreCase(f.getTableName())))
                  .toList();

              queryInfoList.forEach(queryInfo -> {
                TableInfo tableInfo = tableInfoList.stream()
                    .filter(f -> f.getTableName().equals(queryInfo.getName()))
                    .findAny()
                    .orElseThrow(() -> new NotFoundException("Table info not found.."));

                ProfileTaskQueryKey profileTaskQueryKey = new ProfileTaskQueryKey(
                    key.getProfileId(), taskInfo.getId(), queryInfo.getId());

                if (taskExecutorPool.get(profileTaskQueryKey) != null) {
                  throw new IllegalStateException("Task executor already exists for " + profileTaskQueryKey);
                }

                TaskExecutor taskExecutor =
                    new TaskExecutor(profileInfo, taskInfo, queryInfo, tableInfo, connectionInfo,
                                     connectionPoolManager,
                                     sqlQueryState,
                                     eventDispatcher,
                                     httpResponseFetcher,
                                     encryptDecrypt,
                                     exporterParser,
                                     dStore);

                taskExecutorPool.add(profileTaskQueryKey, taskExecutor);
              });
            });

        collector.start(profileInfo);
      } catch (RuntimeException ex) {
        cleanupAfterFailedStart(profileInfo, key);
        throw ex;
      }
    } else if (ActionName.STOP.name().equals(actionName)) {
      ProfileInfo profileInfo = profileManager.getProfileInfoById(key.getProfileId());

      if (eventDispatcher.isProfileOnDashboardRunning(key.getProfileId())) {
        String message = String.format("Charts running on the Dashboard tab for the %s", profileInfo.getName());
        SwingUtilities.invokeLater(() ->
                                       DialogHelper.showMessageDialog(null, message, "Information"));
      }

      profileManager.setProfileInfoStatusById(key.getProfileId(), RunStatus.NOT_RUNNING);
      eventDispatcher.fireOnStopOnWorkspaceProfileView(key.getProfileId());

      collector.stop(profileInfo);
    } else if (ActionName.PREVIEW.name().equals(actionName)) {
      handlePreviewAction(key);
    }

    setProfileStatusJLabel(key);
  }

  private void cleanupAfterFailedStart(ProfileInfo profileInfo, ProfileTaskQueryKey key) {
    profileManager.setProfileInfoStatusById(key.getProfileId(), RunStatus.NOT_RUNNING);
    eventDispatcher.fireOnStopOnWorkspaceProfileView(key.getProfileId());
    collector.stop(profileInfo);
  }

  private void handlePreviewAction(ProfileTaskQueryKey key) {
    SwingUtilities.invokeLater(() -> {
      if (previewModule != null && previewModule.getModel().getKey().equals(key)) {
        log.info("Already running preview model by key: {}", key);
      } else {
        eventDispatcher.clearListenerPreviewByClass(PreviewModule.class);
        previewModule = previewModuleFactory.create(PreviewMode.PREVIEW, key);
        eventDispatcher.addCollectStartStopPreviewListener(key, previewModule);
      }

      previewModule.show();
    });
  }

  private void setProfileStatusJLabel(ProfileTaskQueryKey key) {
    ProfileInfo profileInfo = profileManager.getProfileInfoById(key.getProfileId());
    if (profileInfo != null) {
      SwingUtilities.invokeLater(() ->
                                     view.getProfileActionPanel().setButtonState(profileInfo.getName(), profileInfo.getStatus()));
    }
  }

  @Override
  public void receive(Message message) {
    log.info("Message received: {}", message.action());

    switch (message.action()) {
      case SET_PROFILE_TASK_QUERY_KEY -> {
        SwingUtilities.invokeLater(() -> {
          key = message.parameters().get("key");
          profileSelected = true;

          ProfileInfo profileInfo = profileManager.getProfileInfoById(key.getProfileId());
          if (profileInfo != null) {
            view.getProfileActionPanel().getPreview().setEnabled(true);
            view.getProfileActionPanel().getPreview().setToolTipText(null);
            view.getProfileActionPanel().setButtonState(profileInfo.getName(), profileInfo.getStatus());
          }
        });
      }
      case START_PROFILE, STOP_PROFILE, PREVIEW_PROFILE -> {
        ProfileTaskQueryKey actionKey = message.parameters().get("key");
        if (actionKey == null) {
          log.warn("No key in message for action {}", message.action());
          return;
        }
        String actionName = switch (message.action()) {
          case START_PROFILE -> ActionName.START.name();
          case STOP_PROFILE -> ActionName.STOP.name();
          default -> ActionName.PREVIEW.name();
        };
        submitAction(actionName, actionKey);
      }
    }
  }
}