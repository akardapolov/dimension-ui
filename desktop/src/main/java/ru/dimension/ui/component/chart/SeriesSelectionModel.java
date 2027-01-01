package ru.dimension.ui.component.chart;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import ru.dimension.db.model.output.GanttColumnCount;

public final class SeriesSelectionModel {

  private SeriesSelectionModel() {
  }

  public static LinkedHashSet<String> resolveSelectedSeries(List<String> distinct,
                                                             List<GanttColumnCount> ganttColumns,
                                                             int showSeries,
                                                             Collection<String> preselected) {
    LinkedHashSet<String> selected = new LinkedHashSet<>();
    if (preselected != null && !preselected.isEmpty()) {
      selected.addAll(preselected);
      return selected;
    }

    List<String> sorted = sortByActivity(distinct, ganttColumns);
    int limit = Math.max(0, Math.min(showSeries, sorted.size()));
    for (int i = 0; i < limit; i++) {
      selected.add(sorted.get(i));
    }
    return selected;
  }

  public static List<String> sortByActivity(List<String> distinct,
                                             List<GanttColumnCount> ganttColumns) {
    Map<String, Double> countMap = buildCountMap(ganttColumns);
    List<String> sorted = distinct == null ? new ArrayList<>() : new ArrayList<>(distinct);
    sorted.sort((first, second) -> Double.compare(
        countMap.getOrDefault(second, 0.0),
        countMap.getOrDefault(first, 0.0)
    ));
    return sorted;
  }

  private static Map<String, Double> buildCountMap(List<GanttColumnCount> ganttColumns) {
    Map<String, Double> countMap = new HashMap<>();
    if (ganttColumns == null) {
      return countMap;
    }
    for (GanttColumnCount column : ganttColumns) {
      if (column.getKey() == null || column.getGantt() == null) {
        continue;
      }
      double count = column.getGantt().values().stream().mapToDouble(Number::doubleValue).sum();
      countMap.merge(column.getKey(), count, Double::sum);
    }
    return countMap;
  }
}
