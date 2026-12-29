package ru.dimension.ui.component.chart.function;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.exception.BeginEndWrongOrderException;
import ru.dimension.db.exception.SqlColMetadataException;
import ru.dimension.db.model.GroupFunction;
import ru.dimension.db.model.filter.CompositeFilter;
import ru.dimension.db.model.output.StackedColumn;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.component.chart.StackedChart;
import ru.dimension.ui.helper.FilterHelper;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.info.QueryInfo;

@Log4j2
public class CountHandler extends FunctionHandler {

  private Map<CProfile, LinkedHashSet<String>> topMapSelected;

  public CountHandler(ProfileTaskQueryKey profileTaskQueryKey,
                      Metric metric,
                      QueryInfo queryInfo,
                      DStore dStore) {
    super(profileTaskQueryKey, metric, queryInfo, dStore);
  }

  @Override
  public void fillSeriesData(long begin, long end, Set<String> series) {
    try {
      fillSeries(handleFunctionComplex(begin, end), series);
    } catch (SqlColMetadataException | BeginEndWrongOrderException e) {
      log.error(e);
      throw new RuntimeException(e);
    }
  }

  @Override
  public void setFilter(Map<CProfile, LinkedHashSet<String>> topMapSelected) {
    this.topMapSelected = topMapSelected;
  }

  @Override
  public void handleFunction(long begin,
                             long end,
                             boolean isClientRealTime,
                             long finalX,
                             double yK,
                             Set<String> series,
                             StackedChart stackedChart) {
    try {
      List<StackedColumn> columns = handleFunctionComplex(begin, end);
      long x = isClientRealTime
          ? (columns.isEmpty() ? finalX : columns.getFirst().getKey())
          : finalX;

      fillSeries(columns, series);
      addCountValues(columns, series, x, yK, stackedChart);
    } catch (SqlColMetadataException | BeginEndWrongOrderException e) {
      throw new RuntimeException(e);
    }
  }

  @Override
  public void handleFunction(long begin,
                             long end,
                             double yK,
                             Set<String> series,
                             Map<CProfile, LinkedHashSet<String>> topMapSelected,
                             StackedChart stackedChart) {
    try {
      CompositeFilter filter = FilterHelper.toCompositeFilter(topMapSelected);
      List<StackedColumn> columns = loadStacked(GroupFunction.COUNT, filter, begin, end);
      addCountValues(columns, series, begin, yK, stackedChart);
    } catch (SqlColMetadataException | BeginEndWrongOrderException e) {
      throw new RuntimeException(e);
    }
  }

  @Override
  public List<StackedColumn> handleFunctionComplex(long begin, long end)
      throws BeginEndWrongOrderException, SqlColMetadataException {
    CompositeFilter filter = topMapSelected != null
        ? FilterHelper.toCompositeFilter(topMapSelected)
        : null;

    return loadStacked(GroupFunction.COUNT, filter, begin, end);
  }

  private void addCountValues(List<StackedColumn> columns,
                              Set<String> series,
                              long x,
                              double yK,
                              StackedChart stackedChart) {
    Map<String, Long> sums = columns.stream()
        .map(StackedColumn::getKeyCount)
        .filter(Objects::nonNull)
        .flatMap(map -> map.entrySet().stream())
        .collect(Collectors.groupingBy(
            entry -> Objects.requireNonNullElse(entry.getKey(), ""),
            Collectors.summingLong(Map.Entry::getValue)));

    for (String seriesName : new ArrayList<>(series)) {
      try {
        stackedChart.loadSeriesColorInternal(profileTaskQueryKey.getColorProfileName(), seriesName);
        stackedChart.addSeriesValue(x, sums.getOrDefault(seriesName, 0L) / yK, seriesName);
      } catch (Exception ex) {
        log.error("addCountValues failed: x={}, series={}", x, seriesName, ex);
      }
    }
  }
}
