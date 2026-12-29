package ru.dimension.ui.collector.by;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.extern.log4j.Log4j2;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.TableInfo;

@Log4j2
public class ByServer implements ByTarget {

  private final ProfileTaskQueryKey profileTaskQueryKey;
  private final QueryInfo queryInfo;
  private final Connection connection;

  private final String columnTimestamp;

  private final String identifierQuote;

  public ByServer(ProfileTaskQueryKey profileTaskQueryKey,
                  QueryInfo queryInfo,
                  TableInfo tableInfo,
                  Connection connection) {
    this.profileTaskQueryKey = profileTaskQueryKey;
    this.queryInfo = queryInfo;
    this.connection = connection;
    if (tableInfo.getCProfiles() == null || tableInfo.getCProfiles().isEmpty()) {
      throw new IllegalStateException("Table info for " + tableInfo.getTableName() + " has no CProfiles");
    }
    this.columnTimestamp = getColumnTimestamp(tableInfo);
    String quote;
    try {
      quote = connection.getMetaData().getIdentifierQuoteString();
    } catch (SQLException e) {
      quote = "\"";
    }
    if (quote == null || quote.isBlank()) {
      quote = "\"";
    }
    this.identifierQuote = quote;
  }

  @Override
  public PreparedStatement getPreparedStatement(Connection connection, long begin, long end) throws SQLException {
    String sqlText = buildSqlText();

    PreparedStatement ps = connection.prepareStatement(sqlText);
    try {
      ps.setTimestamp(1, new Timestamp(begin));
      ps.setTimestamp(2, new Timestamp(end));
    } catch (SQLException | RuntimeException e) {
      try {
        ps.close();
      } catch (SQLException closeEx) {
        e.addSuppressed(closeEx);
      }
      throw e;
    }

    log.debug("By server: {} begin: {} end: {}", profileTaskQueryKey, toLocalDateTime(begin), toLocalDateTime(end));

    return ps;
  }

  public void validateQuery() throws SQLException {
    try (PreparedStatement ps = connection.prepareStatement(buildSqlText())) {
      Timestamp epoch = new Timestamp(0);
      ps.setTimestamp(1, epoch);
      ps.setTimestamp(2, epoch);
      try {
        ps.setQueryTimeout(10);
      } catch (SQLException e) {
        log.debug("Query timeout not supported by driver", e);
      }
      ps.setMaxRows(1);
      try (ResultSet rs = ps.executeQuery()) {
        rs.next();
      }
    }
  }

  private String buildSqlText() {
    String quotedColumn = identifierQuote + columnTimestamp.replace(identifierQuote, identifierQuote + identifierQuote) + identifierQuote;
    String baseQuery = queryInfo.getText().trim().replaceAll(";+$", "");

    return "SELECT * FROM (" + baseQuery + "\n) t "
        + " WHERE t." + quotedColumn + " >= ? AND t." + quotedColumn + " < ? "
        + " ORDER BY t." + quotedColumn;
  }

  private LocalDateTime toLocalDateTime(long ofEpochMilli) {
    return LocalDateTime.ofInstant(Instant.ofEpochMilli(ofEpochMilli), ZoneId.systemDefault());
  }
}
