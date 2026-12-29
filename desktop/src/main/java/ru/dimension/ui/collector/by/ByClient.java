package ru.dimension.ui.collector.by;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import lombok.extern.log4j.Log4j2;
import ru.dimension.ui.model.info.QueryInfo;

@Log4j2
public class ByClient implements ByTarget {

  private final QueryInfo queryInfo;

  public ByClient(QueryInfo queryInfo) {
    this.queryInfo = queryInfo;
  }

  @Override
  public PreparedStatement getPreparedStatement(Connection connection, long begin, long end) throws SQLException {
    return connection.prepareStatement(queryInfo.getText());
  }
}
