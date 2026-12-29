package ru.dimension.ui.component.chart.function;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import ru.dimension.db.DBase;
import ru.dimension.db.backend.BerkleyDB;
import ru.dimension.db.config.DBaseConfig;
import ru.dimension.db.core.DStore;
import ru.dimension.db.metadata.DataType;
import ru.dimension.db.model.GranularityFunction;
import ru.dimension.db.model.GroupFunction;
import ru.dimension.db.model.PercentileFunction;
import ru.dimension.db.model.output.StackedColumn;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.model.profile.SProfile;
import ru.dimension.db.model.profile.TProfile;
import ru.dimension.db.model.profile.cstype.CSType;
import ru.dimension.db.model.profile.cstype.CType;
import ru.dimension.db.model.profile.cstype.SType;
import ru.dimension.db.model.profile.table.AType;
import ru.dimension.db.model.profile.table.BType;
import ru.dimension.db.model.profile.table.IType;
import ru.dimension.db.model.profile.table.TType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class PercentileStackedSumAvgTest {

  @TempDir
  static File databaseDir;

  private BerkleyDB berkleyDB;
  private DBase dBase;
  private DStore dStore;
  private TProfile tProfile;

  private final String tableName = "percentile_sum_avg_test";
  private final long startTime = 1707387748310L;

  @BeforeAll
  public void init() throws Exception {
    berkleyDB = new BerkleyDB(databaseDir.getAbsolutePath(), true);
    DBaseConfig dBaseConfig = new DBaseConfig().setConfigDirectory(databaseDir.getAbsolutePath());
    dBase = new DBase(dBaseConfig, berkleyDB.getStore());
    dStore = dBase.getDStore();

    SProfile sProfile = new SProfile();
    sProfile.setTableName(tableName);
    sProfile.setTableType(TType.TIME_SERIES);
    sProfile.setIndexType(IType.GLOBAL);
    sProfile.setAnalyzeType(AType.ON_LOAD);
    sProfile.setBackendType(BType.BERKLEYDB);
    sProfile.setCompression(true);

    Map<String, CSType> csTypeMap = new LinkedHashMap<>();
    csTypeMap.put("ID", CSType.builder().isTimeStamp(true).sType(SType.RAW).cType(CType.LONG).dType(DataType.LONG).build());
    csTypeMap.put("VALUE", CSType.builder().isTimeStamp(false).sType(SType.RAW).cType(CType.DOUBLE).dType(DataType.DOUBLE).build());

    sProfile.setCsTypeMap(csTypeMap);

    tProfile = dStore.loadDirectTableMetadata(sProfile);

    dStore.putDataDirect(tableName, rows(startTime, 1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0));
    dStore.putDataDirect(tableName, rows(startTime + 100_000L, 11.0, 12.0, 13.0, 14.0, 15.0, 16.0, 17.0, 18.0, 19.0, 20.0));
  }

  private List<List<Object>> rows(long timestamp, double... values) {
    List<Object> timestamps = new ArrayList<>();
    List<Object> doubles = new ArrayList<>();
    for (double v : values) {
      timestamps.add(timestamp);
      doubles.add(v);
    }
    List<List<Object>> data = new ArrayList<>();
    data.add(timestamps);
    data.add(doubles);
    return data;
  }

  @Test
  public void sumPercentileP90Test() throws Exception {
    List<StackedColumn> result = dStore.getStacked(tableName, valueProfile(),
                                                    GroupFunction.SUM,
                                                    PercentileFunction.P90,
                                                    GranularityFunction.AUTO,
                                                    null,
                                                    Long.MIN_VALUE,
                                                    Long.MAX_VALUE);

    assertFalse(result.isEmpty(), "SUM percentile result must not be empty");
    StackedColumn column = result.getFirst();
    Map<String, Double> keyPercentile = column.getKeyPercentile();
    assertNotNull(keyPercentile);
    assertFalse(keyPercentile.isEmpty(), "keyPercentile must be filled");
    assertEquals(18.0, keyPercentile.get("VALUE"), 0.0001, "P90 of values 1..20");
  }

  @Test
  public void avgPercentileP50Test() throws Exception {
    List<StackedColumn> result = dStore.getStacked(tableName, valueProfile(),
                                                    GroupFunction.AVG,
                                                    PercentileFunction.P50,
                                                    GranularityFunction.AUTO,
                                                    null,
                                                    Long.MIN_VALUE,
                                                    Long.MAX_VALUE);

    assertFalse(result.isEmpty(), "AVG percentile result must not be empty");
    assertNotNull(result.getFirst().getKeyPercentile());
    assertFalse(result.getFirst().getKeyPercentile().isEmpty(), "keyPercentile must be filled");
  }

  private CProfile valueProfile() {
    return tProfile.getCProfiles().stream()
        .filter(p -> "VALUE".equals(p.getColName()))
        .findAny()
        .orElseThrow();
  }

  @AfterAll
  public void closeDb() throws Exception {
    berkleyDB.closeDatabase();
    berkleyDB.removeDirectory();
  }
}
