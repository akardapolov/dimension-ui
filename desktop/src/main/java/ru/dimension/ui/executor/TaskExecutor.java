package ru.dimension.ui.executor;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.ui.collector.by.ByClient;
import ru.dimension.ui.collector.by.ByServer;
import ru.dimension.ui.collector.by.ByTarget;
import ru.dimension.ui.collector.collect.AbstractCollect;
import ru.dimension.ui.collector.collect.HttpCollect;
import ru.dimension.ui.collector.collect.JdbcCollect;
import ru.dimension.ui.collector.collect.JmxCollect;
import ru.dimension.ui.collector.collect.OsCollect;
import ru.dimension.ui.collector.collect.prometheus.ExporterParser;
import ru.dimension.ui.collector.http.HttpResponseFetcher;
import ru.dimension.ui.manager.ConnectionPoolManager;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.info.ConnectionInfo;
import ru.dimension.ui.model.info.ProfileInfo;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.model.info.TaskInfo;
import ru.dimension.ui.model.sql.GatherDataMode;
import ru.dimension.ui.security.EncryptDecrypt;
import ru.dimension.ui.router.event.EventDispatcher;
import ru.dimension.ui.state.CollectHealthTracker;
import ru.dimension.ui.state.SqlQueryState;

@Log4j2
public class TaskExecutor {

  private static final int DEFAULT_PULL_TIMEOUT_SECONDS = 30;

  private final ProfileInfo profileInfo;
  private final TaskInfo taskInfo;
  private final QueryInfo queryInfo;

  private final int pullTimeout;

  private final EventDispatcher eventDispatcher;
  private final ConnectionPoolManager connectionPoolManager;
  private final int connectionId;
  private final ProfileTaskQueryKey profileTaskQueryKey;

  private final SqlQueryState sqlQueryState;

  private final AbstractCollect loader;

  private final AtomicBoolean running = new AtomicBoolean(false);
  private final AtomicBoolean started = new AtomicBoolean(false);
  private final AtomicBoolean closed = new AtomicBoolean(false);
  private final CountDownLatch stopSignal = new CountDownLatch(1);
  private volatile Thread periodicTask;
  private long lastExecutionTime;

  public TaskExecutor(ProfileInfo profileInfo,
                      TaskInfo taskInfo,
                      QueryInfo queryInfo,
                      TableInfo tableInfo,
                      ConnectionInfo connectionInfo,
                      ConnectionPoolManager connectionPoolManager,
                      SqlQueryState sqlQueryState,
                      EventDispatcher eventDispatcher,
                      HttpResponseFetcher httpResponseFetcher,
                      EncryptDecrypt encryptDecrypt,
                      ExporterParser exporterParser,
                      DStore dStore) {
    this.profileInfo = profileInfo;
    this.taskInfo = taskInfo;
    this.queryInfo = queryInfo;

    this.eventDispatcher = eventDispatcher;
    this.connectionPoolManager = connectionPoolManager;
    this.connectionId = connectionInfo.getId();
    this.sqlQueryState = sqlQueryState;

    ProfileTaskQueryKey profileTaskQueryKey = new ProfileTaskQueryKey(profileInfo.getId(), taskInfo.getId(), queryInfo.getId());
    this.profileTaskQueryKey = profileTaskQueryKey;

    int rawPullTimeout = taskInfo.getPullTimeout();
    this.pullTimeout = rawPullTimeout > 0 ? rawPullTimeout : DEFAULT_PULL_TIMEOUT_SECONDS;

    try {
      if (GatherDataMode.BY_CLIENT_JDBC.equals(queryInfo.getGatherDataMode())) {
        Supplier<Connection> supplier = () -> {
          try {
            return connectionPoolManager.getConnection(connectionInfo, profileTaskQueryKey);
          } catch (SQLException e) {
            throw new RuntimeException("Failed to get connection for " + connectionInfo.getName(), e);
          }
        };
        Connection connection = supplier.get();
        ByTarget byClient = new ByClient(queryInfo);
        this.loader = new JdbcCollect(byClient, supplier, profileTaskQueryKey,
                                      taskInfo, queryInfo, tableInfo, sqlQueryState, dStore);
      } else if (GatherDataMode.BY_SERVER_JDBC.equals(queryInfo.getGatherDataMode())) {
        Supplier<Connection> supplier = () -> {
          try {
            return connectionPoolManager.getConnection(connectionInfo, profileTaskQueryKey);
          } catch (SQLException e) {
            throw new RuntimeException("Failed to get connection for " + connectionInfo.getName(), e);
          }
        };
        Connection connection = supplier.get();
        ByTarget byServer = new ByServer(profileTaskQueryKey, queryInfo, tableInfo, connection);
        this.loader = new JdbcCollect(byServer, supplier, profileTaskQueryKey,
                                      taskInfo, queryInfo, tableInfo, sqlQueryState, dStore);
      } else if (GatherDataMode.BY_CLIENT_HTTP.equals(queryInfo.getGatherDataMode())) {
        this.loader = new HttpCollect(profileTaskQueryKey,
                                      taskInfo, connectionInfo, queryInfo, tableInfo, sqlQueryState,
                                      httpResponseFetcher, encryptDecrypt, exporterParser, dStore);
      } else if (GatherDataMode.BY_CLIENT_JMX.equals(queryInfo.getGatherDataMode())) {
        this.loader = new JmxCollect(profileTaskQueryKey, connectionInfo, encryptDecrypt,
                                     tableInfo, sqlQueryState, dStore);
      } else if (GatherDataMode.BY_CLIENT_OS.equals(queryInfo.getGatherDataMode())) {
        this.loader = new OsCollect(profileTaskQueryKey, connectionInfo, encryptDecrypt,
                                    tableInfo, sqlQueryState, dStore);
      } else {
        throw new IllegalArgumentException("Unsupported gather data mode: " + queryInfo.getGatherDataMode());
      }
    } catch (Exception e) {
      if (GatherDataMode.BY_CLIENT_JDBC.equals(queryInfo.getGatherDataMode())
          || GatherDataMode.BY_SERVER_JDBC.equals(queryInfo.getGatherDataMode())) {
        connectionPoolManager.releaseTaskConnection(connectionId, profileTaskQueryKey);
      }
      log.error("Failed to create task executor for query {}", queryInfo.getName(), e);
      throw new IllegalStateException("Failed to create task executor for query " + queryInfo.getName(), e);
    }
  }

  public synchronized void start(long startUpTimeMillis) {
    if (closed.get()) {
      log.warn("Task for query {} is stopped, a new executor is required.", queryInfo.getName());
      return;
    }
    if (started.get()) {
      log.warn("Task for query {} is already started, a new executor is required to restart.", queryInfo.getName());
      return;
    }
    started.set(true);
    running.set(true);
    lastExecutionTime = startUpTimeMillis;
    try {
      periodicTask = Thread.ofVirtual()
          .name("TaskExecutor-" + profileInfo.getId() + "-" + taskInfo.getId() + "-" + queryInfo.getId())
          .uncaughtExceptionHandler((t, e) -> log.error("Task crashed: {}", t, e))
          .start(this::loop);
    } catch (RuntimeException | Error e) {
      running.set(false);
      started.set(false);
      throw e;
    }
  }

  private void loop() {
    try {
      while (running.get()) {
        try {
          run();
        } catch (Exception e) {
          log.error("Uncaught exception in task execution loop for query {}", queryInfo.getName(), e);
        } catch (Throwable t) {
          if (t instanceof VirtualMachineError) {
            log.fatal("Fatal error in task execution loop for query {}, shutting down", queryInfo.getName(), t);
            throw t;
          }
          log.error("Uncaught throwable in task execution loop for query {}", queryInfo.getName(), t);
        }
        long executionTime = System.currentTimeMillis() - lastExecutionTime;
        long periodMillis = pullTimeout * 1000L;
        if (executionTime > periodMillis) {
          log.warn("Task execution took too long ({}ms), more than task pull timeout", executionTime);
        }
        long sleepMillis = Math.max(0L, periodMillis - executionTime);
        try {
          if (stopSignal.await(sleepMillis, TimeUnit.MILLISECONDS)) {
            break;
          }
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          break;
        }
        lastExecutionTime = System.currentTimeMillis();
      }
    } finally {
      log.info("Task executor thread for query {} has stopped.", queryInfo.getName());
      running.set(false);
    }
  }

  /** Non-blocking stop signal for the two-phase stop in the pool. */
  public void requestStop() {
    running.set(false);
    stopSignal.countDown();
  }

  public synchronized void stop() {
    requestStop();
    if (!closed.compareAndSet(false, true)) {
      return;
    }
    Thread taskThread = periodicTask;
    if (taskThread != null) {
      try {
        if (!taskThread.join(Duration.ofSeconds(pullTimeout + 5L))) {
          log.warn("Task executor thread for query {} did not stop in time, interrupting", queryInfo.getName());
          taskThread.interrupt();
          if (!taskThread.join(Duration.ofSeconds(5))) {
            log.error("Task executor thread for query {} is still alive after interrupt", queryInfo.getName());
          }
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
    try {
      loader.close();
    } finally {
      CollectHealthTracker.getInstance().remove(profileTaskQueryKey);
      connectionPoolManager.releaseTaskConnection(connectionId, profileTaskQueryKey);
    }
  }

  public boolean isRunning() {
    return running.get();
  }

  private void run() {
    Instant before = Instant.now();

    eventDispatcher.fireOnStartCollect(profileTaskQueryKey);
    try {
      loader.collect();
    } finally {
      eventDispatcher.fireOnStopCollect(profileTaskQueryKey);
    }

    long serverNow = System.currentTimeMillis() - queryInfo.getDeltaLocalServerTime();
    CollectHealthTracker.getInstance().recordTick(
        profileTaskQueryKey,
        sqlQueryState.getLastTimestamp(profileTaskQueryKey),
        serverNow,
        pullTimeout * 1000L,
        loader.getLastCollectError());

    Instant after = Instant.now();

    double range = ((double) after.toEpochMilli() - (double) before.toEpochMilli()) / 1000;
    log.debug("Task: {}, Query: {}, execution (sec): {}", taskInfo.getName(), queryInfo.getName(), range);
  }
}
