package ru.dimension.ui.collector.by;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import ru.dimension.ui.exception.NotFoundException;
import ru.dimension.ui.model.info.TableInfo;

public interface ByTarget {

  PreparedStatement getPreparedStatement(Connection connection, long begin, long end) throws SQLException;

  default String getColumnTimestamp(TableInfo tableInfo) {
    return tableInfo.getCProfiles()
        .stream()
        .filter(f -> f.getCsType().isTimeStamp())
        .findFirst()
        .orElseThrow(() -> new NotFoundException("Not found column timestamp: " + tableInfo.getTableName()))
        .getColName();
  }

  default long nextTimestamp(long end, long lastDbTimestamp) {
    return lastDbTimestamp > 0 ? lastDbTimestamp + 1 : end;
  }
}
