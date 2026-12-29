package ru.dimension.ui.collector;

import java.sql.Connection;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import javax.management.remote.JMXConnector;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.model.profile.SProfile;
import ru.dimension.db.model.profile.TProfile;
import ru.dimension.db.model.profile.table.BType;
import ru.dimension.db.model.profile.table.IType;
import ru.dimension.db.model.profile.table.TType;
import ru.dimension.ui.collector.by.ByServer;
import ru.dimension.ui.collector.collect.common.JmxProtocol;
import ru.dimension.ui.collector.collect.os.LocalOsMetricsSource;
import ru.dimension.ui.collector.collect.prometheus.ExporterParser;
import ru.dimension.ui.collector.http.HttpResponseFetcher;
import ru.dimension.ui.model.sql.GatherDataMode;
import ru.dimension.ui.executor.TaskExecutor;
import ru.dimension.ui.executor.TaskExecutorPool;
import ru.dimension.ui.model.info.ConnectionInfo;
import ru.dimension.ui.model.info.ProfileInfo;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.model.parse.ParseType;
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
      ensureLocalDefaults(tableInfo);
      TProfile tProfile = dStore.loadJdbcTableMetadata(connection, queryInfo.getText(), tableInfo.getSProfile());
      long localDateTime = System.currentTimeMillis();
      long serverDateTime = getSysdate(queryInfo.getDbType().getQuery(), connection, log, queryInfo.getServerZoneId());

      var prevTableType = tableInfo.getTableType();
      var prevIndexType = tableInfo.getIndexType();
      var prevBackendType = tableInfo.getBackendType();
      var prevCompression = tableInfo.getCompression();
      var prevCProfiles = tableInfo.getCProfiles();

      applyMetadata(tableInfo, tProfile);

      if (GatherDataMode.BY_SERVER_JDBC.equals(queryInfo.getGatherDataMode())) {
        try {
          new ByServer(profileTaskQueryKey, queryInfo, tableInfo, connection).validateQuery();
        } catch (Exception e) {
          tableInfo.setTableType(prevTableType);
          tableInfo.setIndexType(prevIndexType);
          tableInfo.setBackendType(prevBackendType);
          tableInfo.setCompression(prevCompression);
          tableInfo.setCProfiles(prevCProfiles);
          throw e;
        }
      }

      sqlQueryState.initializeLastTimestamp(profileTaskQueryKey, serverDateTime);
      log.info("Server timestamp for: {} is: {}", profileTaskQueryKey, toLocalDateTime(serverDateTime));
      log.info("Last timestamp for: {} is: {}", profileTaskQueryKey, toLocalDateTime(sqlQueryState.getLastTimestamp(profileTaskQueryKey)));
      queryInfo.setDeltaLocalServerTime(localDateTime - serverDateTime);
      profileManager.updateTable(tableInfo);
    } catch (Exception e) {
      throw new IllegalStateException("Failed to load JDBC metadata for: " + profileTaskQueryKey, e);
    }
  }

  @Override
  public void fillMetadataHttp(ConnectionInfo connectionInfo,
                               QueryInfo queryInfo,
                               TableInfo tableInfo) {
    try {
      SProfile sProfile;
      if (tableInfo.getSProfile().getCsTypeMap().isEmpty()) {
        if (connectionInfo.getParseType() != ParseType.PROMETHEUS) {
          throw new IllegalStateException("Only Prometheus parsing is supported for metadata building, got: " + connectionInfo.getParseType());
        }
        sProfile = new SProfile();
        sProfile.setTableName(tableInfo.getTableName());
        sProfile.setTableType(TType.TIME_SERIES);
        sProfile.setIndexType(IType.LOCAL);
        sProfile.setBackendType(BType.BERKLEYDB);
        sProfile.setCompression(true);
        fillSProfileFromResponse(exporterParser, httpResponseFetcher.fetchResponse(getHttpProtocol(connectionInfo, encryptDecrypt)), connectionInfo.getParseType(), sProfile);
      } else {
        sProfile = tableInfo.getSProfile();
        sProfile.setTableName(tableInfo.getTableName());
        sProfile.setBackendType(BType.BERKLEYDB);
      }

      TProfile tProfile = dStore.loadDirectTableMetadata(sProfile);

      applyMetadata(tableInfo, tProfile);

      queryInfo.setDeltaLocalServerTime(0);

      profileManager.updateTable(tableInfo);
    } catch (Exception e) {
      throw new IllegalStateException("Failed to load HTTP metadata for: " + tableInfo.getTableName(), e);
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

      applyMetadata(tableInfo, tProfile);

      queryInfo.setDbType(connectionInfo.getDbType());
      queryInfo.setDeltaLocalServerTime(0);

      profileManager.updateTable(tableInfo);
    } catch (Exception e) {
      throw new IllegalStateException("Failed to load JMX metadata for: " + tableInfo.getTableName(), e);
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

      boolean freshTable = tableInfo.getSProfile().getCsTypeMap().isEmpty();

      SProfile sProfile;
      if (freshTable) {
        sProfile = new SProfile();
        sProfile.setTableName(tableInfo.getTableName());
        sProfile.setTableType(TType.TIME_SERIES);
        sProfile.setIndexType(IType.LOCAL);
        sProfile.setBackendType(BType.BERKLEYDB);
        sProfile.setCompression(true);
        fillSProfileOs(sProfile, LocalOsMetricsSource.localProcessorCount());
      } else {
        sProfile = tableInfo.getSProfile();
        sProfile.setTableName(tableInfo.getTableName());
        sProfile.setBackendType(BType.BERKLEYDB);
      }

      TProfile tProfile = dStore.loadDirectTableMetadata(sProfile);

      applyMetadata(tableInfo, tProfile);

      if (freshTable && (tableInfo.getDimensionColumnList() == null || tableInfo.getDimensionColumnList().isEmpty())) {
        tableInfo.setDimensionColumnList(List.of(COLUMN_PROC_CPU_MAP, COLUMN_PROC_MEM_MAP));
      }

      if (!freshTable) {
        int processorCount = LocalOsMetricsSource.localProcessorCount();
        List<String> expectedColumns = osColumnNames(processorCount);
        List<String> actualColumns = tProfile.getCProfiles().stream()
            .map(CProfile::getColName)
            .toList();
        Set<String> expectedSet = new HashSet<>(expectedColumns);
        Set<String> actualSet = new HashSet<>(actualColumns);
        List<String> missing = new ArrayList<>(expectedSet);
        missing.removeAll(actualSet);
        if (!missing.isEmpty()) {
          log.warn("OS table '{}' is missing expected columns {} (e.g. core count changed); recreate metadata to collect them",
                   tableInfo.getTableName(), missing);
        }
      }

      queryInfo.setDbType(connectionInfo.getDbType());
      queryInfo.setDeltaLocalServerTime(0);

      profileManager.updateTable(tableInfo);
    } catch (Exception | LinkageError e) {
      throw new IllegalStateException("Failed to load OS metadata for: " + tableInfo.getTableName(), e);
    }
  }

  @Override
  public void start(ProfileInfo profileInfo) {
    long startUpTimeMillis = System.currentTimeMillis();

    int profileId = profileInfo.getId();

    List<ProfileTaskQueryKey> keys = new ArrayList<>();
    profileInfo.getTaskInfoList()
        .forEach(taskId -> profileManager.getQueryInfoList(profileId, taskId)
            .forEach(queryInfo -> {
              ProfileTaskQueryKey profileTaskQueryKey = new ProfileTaskQueryKey(profileId, taskId, queryInfo.getId());
              TaskExecutor taskExecutor = taskExecutorPool.get(profileTaskQueryKey);
              if (taskExecutor == null) {
                throw new IllegalStateException("Task executor not found for " + profileTaskQueryKey);
              }
              keys.add(profileTaskQueryKey);
            }));

    for (ProfileTaskQueryKey key : keys) {
      TaskExecutor taskExecutor = taskExecutorPool.get(key);
      if (taskExecutor == null) {
        throw new IllegalStateException("Task executor not found for " + key);
      }
      try {
        taskExecutor.start(startUpTimeMillis);
      } catch (RuntimeException e) {
        for (ProfileTaskQueryKey k : keys) {
          stopQuietly(k);
        }
        throw e;
      }
    }
  }

  private void stopQuietly(ProfileTaskQueryKey key) {
    TaskExecutor taskExecutor = taskExecutorPool.remove(key);
    if (taskExecutor == null) {
      log.warn("Task executor not found for {} during rollback", key);
      return;
    }
    try {
      taskExecutor.stop();
    } catch (RuntimeException e) {
      log.error("Failed to stop task executor for {} during rollback", key, e);
    }
  }

  @Override
  public void stop(ProfileInfo profileInfo) {
    taskExecutorPool.stopByProfile(profileInfo.getId());
  }

  private void ensureLocalDefaults(TableInfo tableInfo) {
    if (tableInfo.getBackendType() == null) {
      tableInfo.setBackendType(BType.BERKLEYDB);
    }
    if (tableInfo.getIndexType() == null) {
      tableInfo.setIndexType(IType.LOCAL);
    }
  }

  private void applyMetadata(TableInfo tableInfo, TProfile tProfile) {
    ensureLocalDefaults(tableInfo);
    if (tProfile.getTableType() != null) {
      tableInfo.setTableType(tProfile.getTableType());
    }
    if (tProfile.getIndexType() != null) {
      tableInfo.setIndexType(tProfile.getIndexType());
    }
    if (tProfile.getBackendType() != null) {
      tableInfo.setBackendType(tProfile.getBackendType());
    }
    if (tProfile.getCompression() != null) {
      tableInfo.setCompression(tProfile.getCompression());
    }
    if (tProfile.getCProfiles() != null) {
      tableInfo.setCProfiles(tProfile.getCProfiles());
    }
  }

  private LocalDateTime toLocalDateTime(long ofEpochMilli) {
    return LocalDateTime.ofInstant(Instant.ofEpochMilli(ofEpochMilli), TimeZone.getDefault().toZoneId());
  }
}
