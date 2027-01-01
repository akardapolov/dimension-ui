package ru.dimension.ui.component.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.dimension.db.model.output.GanttColumnCount;

public class SeriesSelectionModelTest {

  @Test
  public void selectsTopSeriesByActivity() {
    List<String> distinct = List.of("a", "b", "c");
    List<GanttColumnCount> ganttColumns = List.of(
        ganttColumn("a", 3),
        ganttColumn("b", 10),
        ganttColumn("c", 5)
    );

    LinkedHashSet<String> selected =
        SeriesSelectionModel.resolveSelectedSeries(distinct, ganttColumns, 2, List.of());

    assertEquals(new LinkedHashSet<>(List.of("b", "c")), selected);
  }

  @Test
  public void preselectedSeriesHavePriorityOverDefaultLimit() {
    List<String> distinct = List.of("a", "b", "c");
    List<GanttColumnCount> ganttColumns = List.of(
        ganttColumn("a", 0),
        ganttColumn("b", 100),
        ganttColumn("c", 50)
    );

    LinkedHashSet<String> selected =
        SeriesSelectionModel.resolveSelectedSeries(distinct, ganttColumns, 1, List.of("a"));

    assertEquals(new LinkedHashSet<>(List.of("a")), selected);
  }

  @Test
  public void explicitSelectionIsNotTruncatedByDefaultLimit() {
    List<String> distinct = List.of("a", "b", "c");

    LinkedHashSet<String> selected =
        SeriesSelectionModel.resolveSelectedSeries(distinct, List.of(), 1, List.of("a", "b", "c"));

    assertEquals(new LinkedHashSet<>(List.of("a", "b", "c")), selected);
  }

  @Test
  public void nullDistinctIsHandledAsEmpty() {
    assertTrue(SeriesSelectionModel.resolveSelectedSeries(null, null, 10, null).isEmpty());
    assertTrue(SeriesSelectionModel.sortByActivity(null, null).isEmpty());
  }

  private GanttColumnCount ganttColumn(String key, int count) {
    return GanttColumnCount.builder()
        .key(key)
        .gantt(Map.of(key, count))
        .build();
  }
}
