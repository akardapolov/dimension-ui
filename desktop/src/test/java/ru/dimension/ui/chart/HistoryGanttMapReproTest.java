package ru.dimension.ui.chart;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import ru.dimension.db.DBase;
import ru.dimension.db.config.DBaseConfig;
import ru.dimension.db.core.DStore;
import ru.dimension.db.metadata.DataType;
import ru.dimension.db.model.OrderBy;
import ru.dimension.db.model.output.GanttColumnCount;
import ru.dimension.db.model.output.GanttColumnSum;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.model.profile.SProfile;
import ru.dimension.db.model.profile.TProfile;
import ru.dimension.db.model.profile.cstype.CSType;
import ru.dimension.db.model.profile.cstype.CType;
import ru.dimension.db.model.profile.cstype.SType;
import ru.dimension.db.model.profile.table.BType;
import ru.dimension.db.model.profile.table.IType;
import ru.dimension.db.model.profile.table.TType;
import ru.dimension.ui.warehouse.backend.BerkleyDB;

@Log4j2
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class HistoryGanttMapReproTest {

  private static final String TABLE_NAME = "os_gantt_repro";
  private static final String MAP_COLUMN = "procCpuMap";
  private static final String VALUE_COLUMN = "cpuLoad";
  private static final int PROCESS_COUNT = 40;
  private static final long SAMPLE_INTERVAL_MS = 5000L;
  private static final long DATA_SPAN_HOURS = 25;

  @TempDir
  static File databaseDir;

  private BerkleyDB berkleyDB;
  private DStore dStore;
  private TProfile tProfile;
  private CProfile procCpuMap;

  @BeforeAll
  public void init() throws Exception {
    berkleyDB = new BerkleyDB(databaseDir.getAbsolutePath());
    DBase dBase = new DBase(new DBaseConfig().setConfigDirectory(databaseDir.getAbsolutePath()),
                            berkleyDB.getStore());
    dStore = dBase.getDStore();

    tProfile = createTable();
    procCpuMap = tProfile.getCProfiles().stream()
        .filter(p -> p.getColName().equals(MAP_COLUMN))
        .findFirst()
        .orElseThrow();

    loadData();
  }

  private TProfile createTable() throws Exception {
    SProfile sProfile = new SProfile();
    sProfile.setTableName(TABLE_NAME);
    sProfile.setTableType(TType.TIME_SERIES);
    sProfile.setIndexType(IType.LOCAL);
    sProfile.setBackendType(BType.BERKLEYDB);
    sProfile.setCompression(true);

    Map<String, CSType> csTypeMap = new LinkedHashMap<>();
    csTypeMap.put("ID", CSType.builder().isTimeStamp(true).sType(SType.RAW).cType(CType.LONG).dType(DataType.LONG).build());
    csTypeMap.put(VALUE_COLUMN, CSType.builder().isTimeStamp(false).sType(SType.RAW).cType(CType.DOUBLE).dType(DataType.DOUBLE).build());
    csTypeMap.put(MAP_COLUMN, CSType.builder().isTimeStamp(false).sType(SType.RAW).cType(CType.STRING).dType(DataType.MAP).build());
    sProfile.setCsTypeMap(csTypeMap);

    return dStore.loadDirectTableMetadata(sProfile);
  }

  private void loadData() throws Exception {
    long now = System.currentTimeMillis();
    long begin = now - DATA_SPAN_HOURS * 3600_000L;
    Random random = new Random(42);
    int rows = 0;

    for (long ts = begin; ts <= now; ts += SAMPLE_INTERVAL_MS) {
      Map<String, Object> values = new LinkedHashMap<>();
      values.put("ID", ts);
      values.put(VALUE_COLUMN, 10.0 + random.nextDouble() * 90);

      Map<String, Long> cpuMap = new LinkedHashMap<>();
      for (int i = 0; i < PROCESS_COUNT; i++) {
        cpuMap.put("proc_" + i, (long) (1 + random.nextInt(10)));
      }
      values.put(MAP_COLUMN, cpuMap);

      List<List<Object>> row = new ArrayList<>();
      for (CProfile cProfile : tProfile.getCProfiles()) {
        List<Object> col = new ArrayList<>(1);
        col.add(values.get(cProfile.getColName()));
        row.add(cProfile.getColId(), col);
      }
      dStore.putDataDirect(TABLE_NAME, row);
      rows++;
    }

    log.info("Loaded {} rows into {}", rows, TABLE_NAME);
  }

  @Test
  public void compareRealtimeAndHistoryGantt() throws Exception {
    long now = System.currentTimeMillis();

    long rtBegin = now - 10 * 60_000L;
    long rtEnd = now;

    LocalDateTime startOfDay = LocalDate.now().plusDays(1).atStartOfDay();
    long histEnd = startOfDay.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1;
    long histBegin = histEnd - 24L * 60 * 60 * 1000 + 1;

    long t0 = System.currentTimeMillis();
    List<String> rtDistinct = dStore.getDistinct(TABLE_NAME, procCpuMap, OrderBy.DESC, null, 6000, rtBegin, rtEnd);
    long rtDistinctMs = System.currentTimeMillis() - t0;

    t0 = System.currentTimeMillis();
    List<GanttColumnCount> rtGantt = dStore.getGanttCount(TABLE_NAME, procCpuMap, procCpuMap, null, rtBegin, rtEnd);
    long rtGanttMs = System.currentTimeMillis() - t0;

    t0 = System.currentTimeMillis();
    List<String> histDistinct = dStore.getDistinct(TABLE_NAME, procCpuMap, OrderBy.DESC, null, 6000, histBegin, histEnd);
    long histDistinctMs = System.currentTimeMillis() - t0;

    t0 = System.currentTimeMillis();
    List<GanttColumnCount> histGantt = dStore.getGanttCount(TABLE_NAME, procCpuMap, procCpuMap, null, histBegin, histEnd);
    long histGanttMs = System.currentTimeMillis() - t0;

    log.info("REALTIME range span={}ms: distinctSize={}, ganttColumns={}, distinctMs={}, ganttMs={}",
             rtEnd - rtBegin, rtDistinct.size(), rtGantt.size(), rtDistinctMs, rtGanttMs);
    log.info("HISTORY  range span={}ms: distinctSize={}, ganttColumns={}, distinctMs={}, ganttMs={}",
             histEnd - histBegin, histDistinct.size(), histGantt.size(), histDistinctMs, histGanttMs);

    org.junit.jupiter.api.Assertions.assertFalse(rtGantt.isEmpty(), "realtime gantt must not be empty");
    org.junit.jupiter.api.Assertions.assertFalse(histGantt.isEmpty(), "history gantt must not be empty");
    org.junit.jupiter.api.Assertions.assertFalse(histDistinct.isEmpty(), "history distinct must not be empty");

    double rtTotal = sumGantt(rtGantt);
    double histTotal = sumGantt(histGantt);
    log.info("REALTIME gantt total count={}", rtTotal);
    log.info("HISTORY  gantt total count={}", histTotal);

    org.junit.jupiter.api.Assertions.assertTrue(rtTotal > 0, "realtime gantt total must be positive");
    org.junit.jupiter.api.Assertions.assertTrue(histTotal > 0, "history gantt total must be positive");
  }

  @Test
  public void compareDetailGanttPaths() throws Exception {
    LocalDateTime startOfDay = LocalDate.now().plusDays(1).atStartOfDay();
    long histEnd = startOfDay.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1;
    long histBegin = histEnd - 24L * 60 * 60 * 1000 + 1;

    CProfile cpuLoad = tProfile.getCProfiles().stream()
        .filter(p -> p.getColName().equals(VALUE_COLUMN))
        .findFirst()
        .orElseThrow();

    long t0 = System.currentTimeMillis();
    List<GanttColumnCount> countGantt = dStore.getGanttCount(TABLE_NAME, procCpuMap, cpuLoad, null, histBegin, histEnd);
    long countMs = System.currentTimeMillis() - t0;

    t0 = System.currentTimeMillis();
    List<GanttColumnSum> sumGantt = dStore.getGanttSum(TABLE_NAME, procCpuMap, cpuLoad, null, histBegin, histEnd);
    long sumMs = System.currentTimeMillis() - t0;

    t0 = System.currentTimeMillis();
    List<GanttColumnSum> sumMap = dStore.getGanttSum(TABLE_NAME, procCpuMap, procCpuMap, null, histBegin, histEnd);
    long sumMapMs = System.currentTimeMillis() - t0;

    log.info("DETAIL COUNT(procCpuMap,cpuLoad): columns={}, ms={}", countGantt.size(), countMs);
    log.info("DETAIL SUM(procCpuMap,cpuLoad): columns={}, ms={}", sumGantt.size(), sumMs);
    log.info("DETAIL SUM(procCpuMap,procCpuMap): columns={}, ms={}", sumMap.size(), sumMapMs);

    org.junit.jupiter.api.Assertions.assertFalse(countGantt.isEmpty(), "detail count gantt must not be empty");
    org.junit.jupiter.api.Assertions.assertFalse(sumGantt.isEmpty(), "detail sum gantt must not be empty");
  }

  @Test
  public void compareFloatingPointDistinctAndGanttKeys() throws Exception {
    LocalDateTime startOfDay = LocalDate.now().plusDays(1).atStartOfDay();
    long histEnd = startOfDay.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1;
    long histBegin = histEnd - 24L * 60 * 60 * 1000 + 1;

    CProfile cpuLoad = tProfile.getCProfiles().stream()
        .filter(p -> p.getColName().equals(VALUE_COLUMN))
        .findFirst()
        .orElseThrow();

    List<String> distinct = dStore.getDistinct(TABLE_NAME, cpuLoad, OrderBy.DESC, null, 6000, histBegin, histEnd);
    List<GanttColumnCount> gantt = dStore.getGanttCount(TABLE_NAME, cpuLoad, cpuLoad, null, histBegin, histEnd);

    java.util.Set<String> ganttKeys = gantt.stream()
        .map(GanttColumnCount::getKey)
        .collect(java.util.stream.Collectors.toSet());
    long matched = distinct.stream().filter(ganttKeys::contains).count();

    log.info("CPU_LOAD distinct={}, gantt={}, matchedKeys={}", distinct.size(), gantt.size(), matched);
    log.info("CPU_LOAD sample distinct={}", distinct.stream().limit(5).toList());
    log.info("CPU_LOAD sample gantt keys={}", gantt.stream().limit(5).map(GanttColumnCount::getKey).toList());

    org.junit.jupiter.api.Assertions.assertFalse(gantt.isEmpty(), "cpuLoad gantt must not be empty");
    org.junit.jupiter.api.Assertions.assertEquals(distinct.size(), matched,
        "distinct series names must match gantt keys");
  }

  @Test
  public void compareStackedKeysWithDistinctNames() throws Exception {
    LocalDateTime startOfDay = LocalDate.now().plusDays(1).atStartOfDay();
    long histEnd = startOfDay.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1;
    long histBegin = histEnd - 24L * 60 * 60 * 1000 + 1;

    CProfile cpuLoad = tProfile.getCProfiles().stream()
        .filter(p -> p.getColName().equals(VALUE_COLUMN))
        .findFirst()
        .orElseThrow();

    List<String> distinct = dStore.getDistinct(TABLE_NAME, cpuLoad, OrderBy.DESC, null, 6000, histBegin, histEnd);
    List<ru.dimension.db.model.output.StackedColumn> stacked =
        dStore.getStacked(TABLE_NAME, cpuLoad, ru.dimension.db.model.GroupFunction.COUNT, null, histBegin, histEnd);

    java.util.Set<String> stackedKeys = stacked.stream()
        .map(ru.dimension.db.model.output.StackedColumn::getKeyCount)
        .filter(java.util.Objects::nonNull)
        .flatMap(m -> m.keySet().stream())
        .collect(java.util.stream.Collectors.toSet());
    java.util.Set<String> distinctSet = new java.util.HashSet<>(distinct);
    long matched = stackedKeys.stream().filter(distinctSet::contains).count();

    log.info("STACKED keys={}, distinct={}, matched={}", stackedKeys.size(), distinct.size(), matched);
    log.info("STACKED sample keys={}", stackedKeys.stream().limit(5).toList());
    log.info("STACKED sample distinct={}", distinct.stream().limit(5).toList());

    org.junit.jupiter.api.Assertions.assertFalse(stacked.isEmpty(), "stacked must not be empty");
  }

  private double sumGantt(List<GanttColumnCount> gantt) {
    return gantt.stream()
        .map(GanttColumnCount::getGantt)
        .filter(m -> m != null)
        .flatMap(m -> m.values().stream())
        .mapToInt(Integer::intValue)
        .sum();
  }

  @AfterAll
  public void closeDb() {
    berkleyDB.closeDatabase();
  }
}
