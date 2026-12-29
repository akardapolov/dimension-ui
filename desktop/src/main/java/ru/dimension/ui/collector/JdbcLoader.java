package ru.dimension.ui.collector;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Date;
import org.apache.logging.log4j.Logger;

public interface JdbcLoader {

  int SYSDATE_QUERY_TIMEOUT_SECONDS = 5;

  default long getSysdate(String statement,
                          Connection connection,
                          Logger log,
                          ZoneId serverZoneId) {
    if (connection == null) {
      throw new IllegalArgumentException("Connection cannot be null");
    }

    long sysdate = 0;

    log.debug("Query to get sysdate: {}", statement);

    try (PreparedStatement ps = connection.prepareStatement(statement)) {
      try {
        ps.setQueryTimeout(SYSDATE_QUERY_TIMEOUT_SECONDS);
      } catch (SQLException e) {
        log.debug("Sysdate query timeout not supported by driver", e);
      }
      try (ResultSet rs = ps.executeQuery()) {
        if (rs.next()) {
          Object obj = rs.getObject(1);

          if (obj == null) {
            throw new IllegalStateException("Server time query returned null value: " + statement);
          }

          log.debug("DB returned class: {}", obj.getClass().getName());

          switch (obj) {
            case Timestamp      ts ->     sysdate = ts.getTime();
            case OffsetDateTime odt ->    sysdate = odt.toInstant().toEpochMilli();
            case LocalDateTime  ldt ->    sysdate = ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            case ZonedDateTime  zdt ->    sysdate = zdt.toInstant().toEpochMilli();
            case Instant        inst ->   sysdate = inst.toEpochMilli();
            case Date           date ->   sysdate = date.getTime();
            case Number         num  ->   sysdate = num.longValue();
            case LocalDate      ld   ->   sysdate = ld.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            default -> log.warn("Unknown date object type: {} - Value: {}", obj.getClass().getName(), obj);
          }
        }
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to get server time with query '" + statement + "': " + e.getMessage(), e);
    }

    if (sysdate == 0) {
      throw new IllegalStateException("Server time query returned no usable value: " + statement);
    }

    return sysdate;
  }
}
