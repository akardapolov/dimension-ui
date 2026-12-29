package ru.dimension.ui.collector.collect;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.function.Supplier;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.ui.collector.JdbcLoader;
import ru.dimension.ui.collector.by.ByTarget;
import ru.dimension.ui.collector.collect.utils.CommonUtil;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.model.info.TaskInfo;
import ru.dimension.ui.state.SqlQueryState;

@Log4j2
public class JdbcCollect extends AbstractCollect implements JdbcLoader {

  private static final long MAX_WINDOW_MILLIS = 24L * 60 * 60 * 1000;

  private static final long SAFETY_LAG_MILLIS = 1000;

  private final ByTarget byTarget;

  private final Supplier<Connection> connectionSupplier;

  private final ProfileTaskQueryKey profileTaskQueryKey;
  private final TaskInfo taskInfo;
  private final QueryInfo queryInfo;
  private final TableInfo tableInfo;
  private final SqlQueryState sqlQueryState;
  private final DStore dStore;

  private int consecutiveErrors = 0;

  public JdbcCollect(ByTarget byTarget,
                     Supplier<Connection> connectionSupplier,
                     ProfileTaskQueryKey profileTaskQueryKey,
                     TaskInfo taskInfo,
                     QueryInfo queryInfo,
                     TableInfo tableInfo,
                     SqlQueryState sqlQueryState,
                     DStore dStore) {
    this.byTarget = byTarget;
    this.connectionSupplier = connectionSupplier;
    this.profileTaskQueryKey = profileTaskQueryKey;
    this.taskInfo = taskInfo;
    this.queryInfo = queryInfo;
    this.tableInfo = tableInfo;
    this.sqlQueryState = sqlQueryState;
    this.dStore = dStore;
  }

  @Override
  public void collect() {
    long begin = sqlQueryState.getLastTimestamp(profileTaskQueryKey);

    try {
      Connection connection = connectionSupplier.get();

      long end = getSysdate(queryInfo.getDbType().getQuery(), connection, log, queryInfo.getServerZoneId());
      end -= SAFETY_LAG_MILLIS;

      long windowStart = limitWindow(begin, end);
      begin = windowStart;

      if (end <= begin) {
        return;
      }

      try (PreparedStatement ps = byTarget.getPreparedStatement(connection, begin, end)) {
        try {
          ps.setQueryTimeout(taskInfo.getPullTimeout() > 0 ? taskInfo.getPullTimeout() : 30);
        } catch (SQLException e) {
          log.debug("Query timeout not supported by driver", e);
        }
        try {
          ps.setFetchSize(RESULT_SET_FETCH_SIZE);
        } catch (SQLException e) {
          log.debug("Fetch size not supported by driver", e);
        }

        try (ResultSet r = ps.executeQuery()) {
          long lastTimeStampDB = dStore.putDataJdbc(tableInfo.getTableName(), r);

          sqlQueryState.setLastTimestamp(profileTaskQueryKey, byTarget.nextTimestamp(end, lastTimeStampDB));
          consecutiveErrors = 0;
          markCollectSuccess();
        }
      }
    } catch (Exception e) {
      logFailure("JDBC collect failed", e);
    }
  }

  private void logFailure(String message, Exception e) {
    String reason = e != null ? CommonUtil.getMessageFromThrowable(e) : "n/a";
    markCollectFailure(message + ": " + reason);
    if (consecutiveErrors == 0) {
      if (e != null) {
        log.error("{} for {}: {}", message, profileTaskQueryKey, reason, e);
      } else {
        log.error("{} for {}: {}", message, profileTaskQueryKey, reason);
      }
    } else if (consecutiveErrors == 10) {
      log.warn("{} for {} (10 consecutive failures, suppressing stacktrace)", message, profileTaskQueryKey);
    }
    consecutiveErrors++;
  }

  private long limitWindow(long begin, long end) {
    if (begin < 0) {
      return end - MAX_WINDOW_MILLIS;
    }
    long maxWindowMillis = MAX_WINDOW_MILLIS;
    if (end - begin > maxWindowMillis) {
      long truncatedTo = end - maxWindowMillis;
      log.warn("JDBC collect window for {} exceeds {} hours, truncating to {} hours (dropping {} ms of data)",
               profileTaskQueryKey,
               MAX_WINDOW_MILLIS / (60 * 60 * 1000),
               MAX_WINDOW_MILLIS / (60 * 60 * 1000),
               (end - begin) - maxWindowMillis);
      return truncatedTo;
    }
    return begin;
  }

  @Override
  public String getProtocol() {
    return CollectorConstants.PROTOCOL_JDBC;
  }
}
