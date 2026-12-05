package ru.dimension.ui.collector;

import java.sql.Connection;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.TimeZone;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import javax.management.remote.JMXConnector;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.profile.SProfile;
import ru.dimension.db.model.profile.TProfile;
import ru.dimension.db.model.profile.table.BType;
import ru.dimension.db.model.profile.table.IType;
import ru.dimension.db.model.profile.table.TType;
import ru.dimension.ui.collector.collect.common.JmxProtocol;
import ru.dimension.ui.collector.collect.prometheus.ExporterParser;
import ru.dimension.ui.collector.http.HttpResponseFetcher;
import ru.dimension.ui.executor.TaskExecutor;
import ru.dimension.ui.executor.TaskExecutorPool;
import ru.dimension.ui.model.info.ConnectionInfo;
import ru.dimension.ui.model.info.ProfileInfo;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.security.EncryptDecrypt;
import ru.dimension.ui.state.SqlQueryState;
import ru.dimension.ui.manager.ProfileManager;
import ru.dimension.ui.model.ProfileTaskQueryKey;

@Log4j2
@Singleton
public class CollectorImpl implements Collector, JdbcLoader, HttpLoader, JmxLoader, OsLoader {

  private final DStore dStore;
  private final SqlQueryState sqlQueryState;

  private final ProfileManager profileManager;
  private final TaskExecutorPool taskExecutorPool;

  private final ExporterParser exporterParser;

  private final HttpResponseFetcher httpResponseFetcher;

  private final EncryptDecrypt encryptDecrypt;

  @Inject
  public CollectorImpl(@Named("localDB") DStore dStore,
                       @Named("sqlQueryState") SqlQueryState sqlQueryState,
                       @Named("profileManager") ProfileManager profileManager,
                       TaskExecutorPool taskExecutorPool,
                       @Named("exporterParser") ExporterParser exporterParser,
                       @Named("httpResponseFetcher") HttpResponseFetcher httpResponseFetcher,
                       EncryptDecrypt encryptDecrypt) {
    this.dStore = dStore;
    this.sqlQueryState = sqlQueryState;
    this.profileManager = profileManager;
    this.taskExecutorPool = taskExecutorPool;
    this.exporterParser = exporterParser;
    this.httpResponseFetcher = httpResponseFetcher;
    this.encryptDecrypt = encryptDecrypt;
  }

  @Override
  public void fillMetadataJdbc(ProfileTaskQueryKey profileTaskQueryKey,
                               QueryInfo queryInfo,
                               TableInfo tableInfo,
                               Connection connection) {
    try {
      TProfile tProfile = dStore.loadJdbcTableMetadata(connection, queryInfo.getText(), tableInfo.getSProfile());

      tableInfo.setTableType(tProfile.getTableType());
      tableInfo.setIndexType(tProfile.getIndexType());
      tableInfo.setBackendType(tProfile.getBackendType());
      tableInfo.setCompression(tProfile.getCompression());
      tableInfo.setCProfiles(tProfile.getCProfiles());

      long localDateTime = System.currentTimeMillis();
      long serverDateTime = getSysdate(queryInfo.getDbType().getQuery(), connection, log);

      queryInfo.setDeltaLocalServerTime(localDateTime - serverDateTime);

      sqlQueryState.initializeLastTimestamp(profileTaskQueryKey, serverDateTime);

      log.info("Server timestamp for: {} is: {}", profileTaskQueryKey, toLocalDateTime(serverDateTime));
      log.info("Last timestamp for: {} is: {}", profileTaskQueryKey, toLocalDateTime(sqlQueryState.getLastTimestamp(profileTaskQueryKey)));

      profileManager.updateTable(tableInfo);

    } catch (Exception e) {
      log.catching(e);
      throw new RuntimeException(e);
    }
  }

  @Override
  public void fillMetadataHttp(ConnectionInfo connectionInfo,
                               QueryInfo queryInfo,
                               TableInfo tableInfo) {
    try {
      SProfile sProfile;
      if (tableInfo.getSProfile().getCsTypeMap().isEmpty()) {
        sProfile = new SProfile();
        sProfile.setTableName(tableInfo.getTableName());
        sProfile.setTableType(TType.TIME_SERIES);
        sProfile.setIndexType(IType.LOCAL);
        sProfile.setBackendType(BType.BERKLEYDB);
        sProfile.setCompression(true);
        fillSProfileFromResponse(exporterParser, httpResponseFetcher.fetchResponse(getHttpProtocol(connectionInfo)), sProfile);
      } else {
        sProfile = tableInfo.getSProfile();
        sProfile.setTableName(tableInfo.getTableName());
        sProfile.setBackendType(BType.BERKLEYDB);
      }

      TProfile tProfile = dStore.loadDirectTableMetadata(sProfile);

      tableInfo.setTableType(tProfile.getTableType());
      tableInfo.setIndexType(tProfile.getIndexType());
      tableInfo.setBackendType(tProfile.getBackendType());
      tableInfo.setCompression(tProfile.getCompression());
      tableInfo.setCProfiles(tProfile.getCProfiles());

      queryInfo.setDeltaLocalServerTime(0);

      profileManager.updateTable(tableInfo);
    } catch (Exception e) {
      log.catching(e);
      throw new RuntimeException(e);
    }
  }

  @Override
  public void fillMetadataJmx(ConnectionInfo connectionInfo,
                              QueryInfo queryInfo,
                              TableInfo tableInfo) {
    try {
      JmxProtocol jmxProtocol = getJmxProtocol(connectionInfo, encryptDecrypt);
      if (!jmxProtocol.isLocal()) {
        try (JMXConnector checkConnector = connect(jmxProtocol)) {
          log.info("JMX connection check for: {} -> {}", connectionInfo.getName(), checkConnector.getConnectionId());
        }
      }

      SProfile sProfile;
      if (tableInfo.getSProfile().getCsTypeMap().isEmpty()) {
        sProfile = new SProfile();
        sProfile.setTableName(tableInfo.getTableName());
        sProfile.setTableType(TType.TIME_SERIES);
        sProfile.setIndexType(IType.LOCAL);
        sProfile.setBackendType(BType.BERKLEYDB);
        sProfile.setCompression(true);
        fillSProfileJmx(sProfile);
      } else {
        sProfile = tableInfo.getSProfile();
        sProfile.setTableName(tableInfo.getTableName());
        sProfile.setBackendType(BType.BERKLEYDB);
      }

      TProfile tProfile = dStore.loadDirectTableMetadata(sProfile);

      tableInfo.setTableType(tProfile.getTableType());
      tableInfo.setIndexType(tProfile.getIndexType());
      tableInfo.setBackendType(tProfile.getBackendType());
      tableInfo.setCompression(tProfile.getCompression());
      tableInfo.setCProfiles(tProfile.getCProfiles());

      queryInfo.setDbType(connectionInfo.getDbType());
      queryInfo.setDeltaLocalServerTime(0);

      profileManager.updateTable(tableInfo);
    } catch (Exception e) {
      log.catching(e);
      throw new RuntimeException(e);
    }
  }

  @Override
  public void fillMetadataOs(ConnectionInfo connectionInfo,
                             QueryInfo queryInfo,
                             TableInfo tableInfo) {
    try {
      if (!getOsProtocol(connectionInfo, encryptDecrypt).isLocal()) {
        throw new IllegalStateException("Remote OS collection is not available yet: " + connectionInfo.getName());
      }

      SProfile sProfile;
      if (tableInfo.getSProfile().getCsTypeMap().isEmpty()) {
        sProfile = new SProfile();
        sProfile.setTableName(tableInfo.getTableName());
        sProfile.setTableType(TType.TIME_SERIES);
        sProfile.setIndexType(IType.LOCAL);
        sProfile.setBackendType(BType.BERKLEYDB);
        sProfile.setCompression(true);
        fillSProfileOs(sProfile, OsLoader.localProcessorCount());
      } else {
        sProfile = tableInfo.getSProfile();
        sProfile.setTableName(tableInfo.getTableName());
        sProfile.setBackendType(BType.BERKLEYDB);
      }

      TProfile tProfile = dStore.loadDirectTableMetadata(sProfile);

      tableInfo.setTableType(tProfile.getTableType());
      tableInfo.setIndexType(tProfile.getIndexType());
      tableInfo.setBackendType(tProfile.getBackendType());
      tableInfo.setCompression(tProfile.getCompression());
      tableInfo.setCProfiles(tProfile.getCProfiles());

      queryInfo.setDbType(connectionInfo.getDbType());
      queryInfo.setDeltaLocalServerTime(0);

      profileManager.updateTable(tableInfo);
    } catch (Exception e) {
      log.catching(e);
      throw new RuntimeException(e);
    }
  }

  @Override
  public void start(ProfileInfo profileInfo) {
    long startUpTimeMillis = System.currentTimeMillis();

    int profileId = profileInfo.getId();

    profileInfo.getTaskInfoList()
        .forEach(taskId -> profileManager.getQueryInfoList(profileId, taskId)
            .forEach(queryInfo -> {
              ProfileTaskQueryKey profileTaskQueryKey = new ProfileTaskQueryKey(profileId, taskId, queryInfo.getId());
              TaskExecutor taskExecutor = taskExecutorPool.get(profileTaskQueryKey);
              if (taskExecutor == null) {
                throw new IllegalStateException("Task executor not found for " + profileTaskQueryKey);
              }
              taskExecutor.start(startUpTimeMillis);
            }));
  }

  @Override
  public void stop(ProfileInfo profileInfo) {
    for (ProfileTaskQueryKey key : profileManager.getProfileTaskQueryKeyList(profileInfo.getId())) {
      TaskExecutor taskExecutor = taskExecutorPool.remove(key);
      if (taskExecutor == null) {
        log.warn("Task executor not found for {}, nothing to stop", key);
        continue;
      }
      try {
        taskExecutor.stop();
      } catch (RuntimeException e) {
        log.error("Failed to stop task executor for {}", key, e);
      }
    }
  }

  private LocalDateTime toLocalDateTime(long ofEpochMilli) {
    return LocalDateTime.ofInstant(Instant.ofEpochMilli(ofEpochMilli), TimeZone.getDefault().toZoneId());
  }
}