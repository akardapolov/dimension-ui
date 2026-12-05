package ru.dimension.ui.collector.collect;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.model.profile.cstype.CType;
import ru.dimension.ui.collector.OsLoader;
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
      dStore.putDataDirect(tableInfo.getTableName(), collectValues(startTime));
    } catch (Exception e) {
      log.catching(e);
      resetSource();
    } finally {
      sqlQueryState.setLastTimestamp(profileTaskQueryKey, startTime);
    }
  }

  @Override
  public String getProtocol() {
    return CollectorConstants.PROTOCOL_OS;
  }

  public void close() {
    closed = true;
    resetSource();
  }

  private List<List<Object>> collectValues(long startTime)
      throws Exception {
    Map<String, Object> values = getSource().sample(startTime);

    List<CProfile> cProfiles = tableInfo.getCProfiles();
    List<List<Object>> data = new ArrayList<>(cProfiles.size());
    for (CProfile cProfile : cProfiles) {
      Object value = values.get(cProfile.getColName());
      if (value == null) {
        value = CType.STRING.equals(cProfile.getCsType().getCType()) ? "" : 0;
      }
      data.add(addValue(value));
    }

    return data;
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
      return new LocalOsMetricsSource();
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

  private ArrayList<Object> addValue(Object value) {
    ArrayList<Object> list = new ArrayList<>(1);
    list.add(value);
    return list;
  }
}
