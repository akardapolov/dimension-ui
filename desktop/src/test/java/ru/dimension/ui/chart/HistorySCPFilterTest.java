package ru.dimension.ui.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static ru.dimension.ui.component.chart.HelperChart.SHOW_SERIES;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.model.profile.TProfile;
import ru.dimension.ui.chart.model.TestDataSet;
import ru.dimension.ui.chart.util.TestDataFactory;
import ru.dimension.ui.component.chart.ChartConfig;
import ru.dimension.ui.component.chart.history.HistoryAdHocSCP;
import ru.dimension.ui.component.chart.history.HistorySCP;
import ru.dimension.ui.model.chart.ChartRange;
import ru.dimension.ui.model.sql.GatherDataMode;
import ru.dimension.ui.model.view.RangeHistory;
import ru.dimension.ui.model.view.SeriesType;

public class HistorySCPFilterTest extends AbstractBackendDataTest {

  private int tableCounter = 0;

  @Test
  public void historyCustomModeFilterSelectsExactSeriesTest() {
    TestDataSet dataSet = TestDataFactory.manyEnums(40);
    TProfile tProfile = createProfileAndLoad(dataSet);
    ChartConfig config = buildHistoryConfig(tProfile, dataSet);
    CProfile yAxis = config.getMetric().getYAxis();
    LinkedHashSet<String> selected = new LinkedHashSet<>(List.of("3", "17"));

    HistorySCP scp = new HistorySCP(
        dStore,
        config,
        config.getChartKey().getProfileTaskQueryKey(),
        Map.of(yAxis, selected)
    );
    scp.initialize();

    assertEquals(SeriesType.CUSTOM, scp.getSeriesType());
    assertNotNull(scp.getFilter());
    assertEquals(selected, scp.getFilter().get(yAxis));
    assertEquals(selected, scp.getSeriesColorMap().keySet());
  }

  @Test
  public void historyAdHocCustomModeWithoutFilterSelectsTopSeriesTest() {
    TestDataSet dataSet = TestDataFactory.manyEnums(40);
    TProfile tProfile = createProfileAndLoad(dataSet);
    ChartConfig config = buildHistoryConfig(tProfile, dataSet);
    CProfile yAxis = config.getMetric().getYAxis();

    HistoryAdHocSCP scp = new HistoryAdHocSCP(
        dStore,
        config,
        config.getChartKey().getProfileTaskQueryKey(),
        null
    );
    scp.initialize();

    assertEquals(SeriesType.CUSTOM, scp.getSeriesType());
    assertNotNull(scp.getFilter());
    LinkedHashSet<String> selected = scp.getFilter().get(yAxis);
    assertNotNull(selected);
    assertEquals(SHOW_SERIES, selected.size());
    assertEquals(selected, scp.getSeriesColorMap().keySet());
  }

  private TProfile createProfileAndLoad(TestDataSet dataSet) {
    String tableName = dataSet.getTableName() + "_" + (tableCounter++);
    TProfile tProfile = getTProfile(tableName);
    TestDataFactory.loadRecordsIntoDStore(dStore, tProfile, dataSet.getRecords());
    return tProfile;
  }

  private ChartConfig buildHistoryConfig(TProfile tProfile, TestDataSet dataSet) {
    ChartConfig config = buildChartConfig(tProfile, GatherDataMode.BY_CLIENT_JDBC);
    ChartRange range = new ChartRange(
        TestDataFactory.getMinTimestamp(dataSet.getRecords()),
        TestDataFactory.getMaxTimestamp(dataSet.getRecords())
    );
    config.getChartInfo().setRangeHistory(RangeHistory.CUSTOM);
    config.getChartInfo().setCustomBegin(range.getBegin());
    config.getChartInfo().setCustomEnd(range.getEnd());
    return config;
  }
}
