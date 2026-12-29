package ru.dimension.ui.component.chart.function;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.exception.BeginEndWrongOrderException;
import ru.dimension.db.exception.SqlColMetadataException;
import ru.dimension.db.exception.TableNameEmptyException;
import ru.dimension.db.model.GroupFunction;
import ru.dimension.db.model.filter.CompositeFilter;
import ru.dimension.db.model.output.StackedColumn;
import ru.dimension.db.model.profile.TProfile;
import ru.dimension.ui.component.chart.FunctionDataHandler;
import ru.dimension.ui.component.chart.StackedChart;
import ru.dimension.ui.exception.SeriesExceedException;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.info.QueryInfo;

@Log4j2
public abstract class FunctionHandler implements FunctionDataHandler {

  protected ProfileTaskQueryKey profileTaskQueryKey;
  protected Metric metric;
  protected QueryInfo queryInfo;
  protected DStore dStore;

  @Getter
  private TProfile tProfile;

  public FunctionHandler(ProfileTaskQueryKey profileTaskQueryKey,
                         Metric metric,
                         QueryInfo queryInfo,
                         DStore dStore) {
    this.profileTaskQueryKey = profileTaskQueryKey;
    this.metric = metric;
    this.queryInfo = queryInfo;
    this.dStore = dStore;
    initTProfile(queryInfo);
  }

  private void initTProfile(QueryInfo queryInfo) {
    try {
      tProfile = this.dStore.getTProfile(queryInfo.getName());
    } catch (TableNameEmptyException e) {
      log.catching(e);
      throw new RuntimeException(e);
    }
  }

  protected List<StackedColumn> loadStacked(GroupFunction groupFunction,
                                            CompositeFilter compositeFilter,
                                            long begin,
                                            long end)
      throws SqlColMetadataException, BeginEndWrongOrderException {
    return dStore.getStacked(queryInfo.getName(), metric.getYAxis(),
                             groupFunction, compositeFilter, begin, end);
  }

  protected Map<String, Double> getActiveDoubleMap(StackedColumn column,
                                                   GroupFunction groupFunction) {
    return switch (groupFunction) {
      case AVG -> column.getKeyAvg() != null ? column.getKeyAvg() : Collections.emptyMap();
      case SUM -> column.getKeySum() != null ? column.getKeySum() : Collections.emptyMap();
      default -> Collections.emptyMap();
    };
  }

  protected void fillSeries(List<StackedColumn> sColumnList,
                            Set<String> series) {
    Set<String> newSeries = sColumnList.stream()
        .map(StackedColumn::getKeyCount)
        .filter(Objects::nonNull)
        .flatMap(map -> map.keySet().stream())
        .filter(Objects::nonNull)
        .collect(Collectors.toSet());

    if (series.containsAll(newSeries)) {
      return;
    }

    Set<String> merged = new LinkedHashSet<>(series);
    merged.addAll(newSeries);
    if (merged.size() > THRESHOLD_SERIES) {
      throw new SeriesExceedException(
          "Column data series exceeds " + THRESHOLD_SERIES
          + ". Not supported to show stacked data.");
    }
    series.addAll(newSeries);
  }

  protected void handleFunction(long begin,
                                long end,
                                boolean isClientRealTime,
                                long finalX,
                                double yK,
                                StackedChart stackedChart,
                                GroupFunction groupFunction) {
    try {
      List<StackedColumn> stackedColumns = loadStacked(groupFunction, null, begin, end);

      long x;
      double y = getY(groupFunction, stackedColumns);

      if (isClientRealTime) {
        x = stackedColumns.isEmpty() ? finalX : stackedColumns.getLast().getTail();
      } else {
        x = finalX;
      }

      stackedChart.addSeriesValue(x, y / yK, metric.getYAxis().getColName());

    } catch (Exception e) {
      log.error("Failed to load stacked data for column '{}' in range [{}, {}]: {}",
                metric.getYAxis().getColName(), begin, end, e.toString(), e);
    }
  }

  protected double getY(GroupFunction groupFunction,
                        List<StackedColumn> stackedColumns) {
    double y = 0;

    Optional<StackedColumn> stackedColumn = stackedColumns.stream().findAny();
    if (stackedColumn.isPresent()) {
      Map<String, Double> keyValues =
          getActiveDoubleMap(stackedColumn.get(), groupFunction);

      if (!keyValues.isEmpty()) {
        String colName = metric.getYAxis().getColName();
        Optional<Double> value = keyValues.entrySet().stream()
            .filter(f -> f.getKey().equalsIgnoreCase(colName))
            .map(Map.Entry::getValue)
            .findAny();

        if (value.isPresent()) {
          y = value.get();
        }
      }
    }

    return y;
  }
}
