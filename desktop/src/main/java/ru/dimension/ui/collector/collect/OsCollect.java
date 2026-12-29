package ru.dimension.ui.collector.collect;

import java.util.List;
import java.util.Map;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.collector.OsLoader;
import ru.dimension.ui.collector.collect.utils.RowUtil;
import ru.dimension.ui.collector.collect.common.OsProtocol;
import ru.dimension.ui.collector.collect.os.LocalOsMetricsSource;
import ru.dimension.ui.collector.collect.os.OsMetricsSource;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.info.ConnectionInfo;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.security.EncryptDecrypt;
import ru.dimension.ui.state.SqlQueryState;

@Log4j2
public class OsCollect extends AbstractCollect implements OsLoader {

  private final ProfileTaskQueryKey profileTaskQueryKey;
  private final TableInfo tableInfo;
  private final SqlQueryState sqlQueryState;
  private final DStore dStore;

  private final OsProtocol osProtocol;

  private volatile OsMetricsSource source;
  private volatile boolean closed;
  private int consecutiveErrors = 0;

  public OsCollect(ProfileTaskQueryKey profileTaskQueryKey,
                   ConnectionInfo connectionInfo,
                   EncryptDecrypt encryptDecrypt,
                   TableInfo tableInfo,
                   SqlQueryState sqlQueryState,
                   DStore dStore) {
    this.profileTaskQueryKey = profileTaskQueryKey;
    this.tableInfo = tableInfo;
    this.sqlQueryState = sqlQueryState;
    this.dStore = dStore;

    this.osProtocol = getOsProtocol(connectionInfo, encryptDecrypt);
  }

  @Override
  public void collect() {
    long startTime = System.currentTimeMillis();

    try {
      if (closed) {
        return;
      }
      OsMetricsSource source = getSource();
      if (source.isWarmUp()) {
        try {
          source.sample(startTime);
          consecutiveErrors = 0;
        } catch (Exception | LinkageError e) {
          if (consecutiveErrors == 0) {
            log.warn("OS collect warm-up sample failed for {}", tableInfo.getTableName(), e);
          } else if (consecutiveErrors == 10) {
            log.warn("OS collect warm-up sample failed for {} (10 consecutive failures, suppressing stacktrace)", tableInfo.getTableName());
          }
          consecutiveErrors++;
          if (consecutiveErrors >= 3) {
            resetSource();
          }
        }
        return;
      }

      dStore.putDataDirect(tableInfo.getTableName(), collectValues(startTime));
      consecutiveErrors = 0;
      markCollectSuccess();
      sqlQueryState.setLastTimestamp(profileTaskQueryKey, startTime);
    } catch (Exception | LinkageError e) {
      markCollectFailure("OS collect failed: " + e);
      if (consecutiveErrors == 0) {
        log.error("OS collect failed for {}", tableInfo.getTableName(), e);
      } else if (consecutiveErrors == 10) {
        log.warn("OS collect failed for {} (10 consecutive failures, suppressing stacktrace)", tableInfo.getTableName());
      }
      consecutiveErrors++;
      if (consecutiveErrors >= 3) {
        resetSource();
      }
    }
  }

  @Override
  public String getProtocol() {
    return CollectorConstants.PROTOCOL_OS;
  }

  @Override
  public void close() {
    closed = true;
    resetSource();
  }

  private List<List<Object>> collectValues(long startTime)
      throws Exception {
    Map<String, Object> values = getSource().sample(startTime);
    return RowUtil.toRow(values, tableInfo.getCProfiles());
  }

  private String getTimestampColumn(TableInfo tableInfo) {
    return tableInfo.getCProfiles().stream()
        .filter(cProfile -> cProfile.getCsType().isTimeStamp())
        .map(CProfile::getColName)
        .findFirst()
        .orElse(COLUMN_TIMESTAMP);
  }

  private OsMetricsSource getSource() {
    OsMetricsSource current = source;
    if (current == null) {
      synchronized (this) {
        current = source;
        if (current == null) {
          if (closed) {
            throw new IllegalStateException("OS collector is stopped for: " + tableInfo.getTableName());
          }
          current = createSource();
          source = current;
        }
      }
    }

    return current;
  }

  private OsMetricsSource createSource() {
    if (osProtocol.isLocal()) {
      return new LocalOsMetricsSource(getTimestampColumn(tableInfo));
    }

    throw new IllegalStateException("Remote OS collection is not available yet: " + tableInfo.getTableName());
  }

  private void resetSource() {
    OsMetricsSource current;
    synchronized (this) {
      current = source;
      source = null;
    }

    if (current != null) {
      current.close();
    }
  }
}
