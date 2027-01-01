package ru.dimension.ui.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.jdesktop.swingx.JXTable;
import org.junit.jupiter.api.Test;
import ru.dimension.db.metadata.DataType;
import ru.dimension.db.model.profile.SProfile;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.model.profile.TProfile;
import ru.dimension.db.model.profile.cstype.CSType;
import ru.dimension.db.model.profile.cstype.CType;
import ru.dimension.db.model.profile.cstype.SType;
import ru.dimension.db.model.profile.table.BType;
import ru.dimension.db.model.profile.table.IType;
import ru.dimension.db.model.profile.table.TType;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.chart.model.TestDataSet;
import ru.dimension.ui.chart.util.TestDataFactory;
import ru.dimension.ui.component.broker.MessageBroker.Component;
import ru.dimension.ui.component.broker.MessageBroker.Panel;
import ru.dimension.ui.component.chart.ChartConfig;
import ru.dimension.ui.component.chart.realtime.ClientRealtimeSCP;
import ru.dimension.ui.component.panel.popup.filter.FilterPanel;
import ru.dimension.ui.component.panel.popup.filter.GanttPopupPanel;
import ru.dimension.ui.model.chart.ChartType;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.db.DBType;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.gui.ChartInfo;
import ru.dimension.ui.model.sql.GatherDataMode;
import ru.dimension.ui.model.view.SeriesType;

public class FilterPanelCustomSelectionTest extends AbstractBackendDataTest {

  @Test
  public void customModeSelectionIsCheckedInFilterTable() throws Exception {
    TestDataSet dataSet = TestDataFactory.manyEnums(40);
    TProfile tProfile = getTProfile("filter_panel_custom_selection");
    TestDataFactory.loadRecordsIntoDStore(dStore, tProfile, dataSet.getRecords());
    ChartConfig config = buildChartConfig(tProfile, GatherDataMode.BY_CLIENT_JDBC);

    ClientRealtimeSCP chart = new ClientRealtimeSCP(
        sqlQueryState,
        dStore,
        config,
        config.getChartKey().getProfileTaskQueryKey()
    );
    chart.initialize();

    assertEquals(SeriesType.CUSTOM, chart.getSeriesType());
    LinkedHashSet<String> selected = new LinkedHashSet<>(chart.getFilter().get(config.getMetric().getYAxis()));

    final FilterPanel[] panelHolder = new FilterPanel[1];
    SwingUtilities.invokeAndWait(() -> {
      FilterPanel panel = new FilterPanel(Component.DASHBOARD);
      TableInfo tableInfo = new TableInfo(tProfile);
      panel.initializeChartPanel(config.getChartKey(), tableInfo, Panel.REALTIME);
      panel.setDataSource(
          dStore,
          config.getMetric(),
          TestDataFactory.getMinTimestamp(dataSet.getRecords()),
          TestDataFactory.getMaxTimestamp(dataSet.getRecords())
      );
      panel.setSeriesColorMap(chart.getSeriesColorMap());
      panel.syncActiveFilters(chart.getFilter());
      assertTrue(panel.getSelectedColumn() == null);
      panel.selectActiveFilterColumn();
      assertNotNull(panel.getSelectedColumn());
      assertEquals(config.getMetric().getYAxis().getColName(), panel.getSelectedColumn().getColName());
      panelHolder[0] = panel;
    });

    FilterPanel panel = panelHolder[0];
    GanttPopupPanel gantt = panel.getFiltersPanel();
    waitForTable(gantt);

    Set<String> checked = new HashSet<>();
    SwingUtilities.invokeAndWait(() -> {
      JXTable table = gantt.getCurrentTable();
      assertNotNull(table);
      for (int row = 0; row < table.getModel().getRowCount(); row++) {
        if (Boolean.TRUE.equals(table.getModel().getValueAt(row, 2))) {
          checked.add(String.valueOf(table.getModel().getValueAt(row, 1)));
        }
      }
      assertTrue(panel.getFilterActiveIndicator().isVisible());
    });

    assertEquals(selected, checked);
  }

  @Test
  public void customModeMapColumnSelectionIsCheckedInFilterTable() throws Exception {
    TProfile tProfile = createMapProfile("filter_panel_map_selection");
    CProfile mapProfile = tProfile.getCProfiles().stream()
        .filter(profile -> profile.getColName().equals("procMemMap"))
        .findFirst()
        .orElseThrow();
    loadMapRow(tProfile, System.currentTimeMillis(), 40);
    TableInfo tableInfo = new TableInfo(tProfile);
    ChartConfig config = buildMapChartConfig(tableInfo, mapProfile);

    ClientRealtimeSCP chart = new ClientRealtimeSCP(
        sqlQueryState,
        dStore,
        config,
        config.getChartKey().getProfileTaskQueryKey()
    );
    chart.initialize();

    assertEquals(SeriesType.CUSTOM, chart.getSeriesType());
    LinkedHashSet<String> selected = new LinkedHashSet<>(chart.getFilter().get(mapProfile));

    final FilterPanel[] panelHolder = new FilterPanel[1];
    SwingUtilities.invokeAndWait(() -> {
      FilterPanel panel = new FilterPanel(Component.DASHBOARD);
      panel.initializeChartPanel(config.getChartKey(), tableInfo, Panel.REALTIME);
      long now = System.currentTimeMillis();
      panel.setDataSource(dStore, config.getMetric(), now - 600_000L, now);
      panel.setSeriesColorMap(chart.getSeriesColorMap());
      panel.syncActiveFilters(chart.getFilter());
      assertTrue(panel.getSelectedColumn() == null);
      panel.selectActiveFilterColumn();
      assertNotNull(panel.getSelectedColumn());
      assertEquals(mapProfile.getColName(), panel.getSelectedColumn().getColName());
      panelHolder[0] = panel;
    });

    FilterPanel panel = panelHolder[0];
    GanttPopupPanel gantt = panel.getFiltersPanel();
    waitForTable(gantt);

    Set<String> checked = new HashSet<>();
    SwingUtilities.invokeAndWait(() -> {
      JXTable table = gantt.getCurrentTable();
      assertNotNull(table);
      for (int row = 0; row < table.getModel().getRowCount(); row++) {
        if (Boolean.TRUE.equals(table.getModel().getValueAt(row, 2))) {
          checked.add(String.valueOf(table.getModel().getValueAt(row, 1)));
        }
      }
      assertTrue(panel.getFilterActiveIndicator().isVisible());
    });

    assertEquals(selected, checked);
  }

  private TProfile createMapProfile(String tableName) throws Exception {
    SProfile sProfile = new SProfile();
    sProfile.setTableName(tableName);
    sProfile.setTableType(TType.TIME_SERIES);
    sProfile.setIndexType(IType.LOCAL);
    sProfile.setBackendType(BType.BERKLEYDB);
    sProfile.setCompression(true);
    Map<String, CSType> csTypeMap = new LinkedHashMap<>();
    csTypeMap.put("ID", CSType.builder().isTimeStamp(true).sType(SType.RAW).cType(CType.LONG).dType(DataType.LONG).build());
    csTypeMap.put("cpuLoad", CSType.builder().isTimeStamp(false).sType(SType.RAW).cType(CType.DOUBLE).dType(DataType.DOUBLE).build());
    csTypeMap.put("procMemMap", CSType.builder().isTimeStamp(false).sType(SType.RAW).cType(CType.STRING).dType(DataType.MAP).build());
    sProfile.setCsTypeMap(csTypeMap);
    return dStore.loadDirectTableMetadata(sProfile);
  }

  private void loadMapRow(TProfile tProfile, long timestamp, int processCount) throws Exception {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("ID", timestamp);
    values.put("cpuLoad", 10.0);
    Map<String, Long> processMap = new LinkedHashMap<>();
    for (int i = 0; i < processCount; i++) {
      processMap.put("proc_" + i, (long) (i + 1));
    }
    values.put("procMemMap", processMap);
    List<List<Object>> row = new ArrayList<>();
    for (CProfile profile : tProfile.getCProfiles()) {
      List<Object> column = new ArrayList<>();
      column.add(values.get(profile.getColName()));
      row.add(profile.getColId(), column);
    }
    dStore.putDataDirect(tProfile.getTableName(), row);
  }

  private ChartConfig buildMapChartConfig(TableInfo tableInfo, CProfile mapProfile) {
    ProfileTaskQueryKey key = new ProfileTaskQueryKey(2, 2, 2);
    ChartConfig config = new ChartConfig();
    Metric metric = new Metric(tableInfo, mapProfile);
    metric.setGroupFunction(GroupFunction.COUNT);
    metric.setChartType(ChartType.STACKED);
    ChartInfo chartInfo = new ChartInfo();
    chartInfo.setRangeRealtime(ru.dimension.ui.model.view.RangeRealTime.TEN_MIN);
    chartInfo.setPullTimeoutClient((int) PULL_TIMEOUT_CLIENT);
    QueryInfo queryInfo = new QueryInfo();
    queryInfo.setId(tableInfo.getTableName().hashCode());
    queryInfo.setName(tableInfo.getTableName());
    queryInfo.setGatherDataMode(GatherDataMode.BY_CLIENT_JDBC);
    queryInfo.setDbType(DBType.POSTGRES);
    config.setChartKey(new ru.dimension.ui.state.ChartKey(key, mapProfile));
    config.setTitle("");
    config.setXAxisLabel(mapProfile.getColName());
    config.setYAxisLabel("Value");
    config.setMetric(metric);
    config.setChartInfo(chartInfo);
    config.setQueryInfo(queryInfo);
    return config;
  }

  private void waitForTable(GanttPopupPanel gantt) throws Exception {
    long deadline = System.currentTimeMillis() + 10_000L;
    AtomicReference<JXTable> tableRef = new AtomicReference<>();
    while (System.currentTimeMillis() < deadline) {
      SwingUtilities.invokeAndWait(() -> tableRef.set(gantt.getCurrentTable()));
      if (tableRef.get() != null) {
        return;
      }
      Thread.sleep(25L);
    }
  }

}
