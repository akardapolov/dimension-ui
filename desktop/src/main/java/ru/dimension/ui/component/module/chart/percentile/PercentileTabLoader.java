package ru.dimension.ui.component.module.chart.percentile;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.filter.CompositeFilter;
import ru.dimension.db.model.output.NumericBucketStat;
import ru.dimension.db.model.output.StackedColumn;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.util.NumericBucketAggregator;
import ru.dimension.ui.component.chart.HelperChart;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.function.NormFunction;
import ru.dimension.ui.model.function.PercentileFunction;

final class PercentileTabLoader {

  static final int MAX_CLASSES = 200;

  sealed interface Loaded permits NumericLoaded, CountLoaded {
  }

  record NumericLoaded(long bucketMs,
                       long[] x,
                       String baseLabel,
                       double[] base,
                       String meanLabel,
                       double[] mean,
                       double[][] percentiles) implements Loaded {
  }

  record CountLoaded(long[] x,
                     double[] all,
                     Map<String, double[]> byClass,
                     Map<String, Long> totals,
                     long total) implements Loaded {
  }

  private PercentileTabLoader() {
  }

  static Loaded load(DStore dStore,
                     String table,
                     CProfile column,
                     GroupFunction groupFunction,
                     NormFunction normFunction,
                     CompositeFilter filter,
                     long begin,
                     long end,
                     long bucketMs) throws Exception {
    if (GroupFunction.COUNT.equals(groupFunction)) {
      return loadCount(dStore, table, column, filter, begin, end, bucketMs, normFunction);
    }
    return loadNumeric(dStore, table, column, groupFunction, filter, begin, end, bucketMs, normFunction);
  }

  private static NumericLoaded loadNumeric(DStore dStore,
                                           String table,
                                           CProfile column,
                                           GroupFunction groupFunction,
                                           CompositeFilter filter,
                                           long begin,
                                           long end,
                                           long bucketMs,
                                           NormFunction normFunction) throws Exception {
    double[] ratios = PercentileFunction.ratios();
    int[] minSamples = new int[ratios.length];
    for (int k = 0; k < ratios.length; k++) {
      minSamples[k] = PercentileMath.minSampleFor(ratios[k]);
    }
    double normFactor = HelperChart.calculateK(bucketMs, normFunction);

    List<NumericBucketStat> stats =
        dStore.getNumericBucketStats(table, column, filter, begin, end, bucketMs, ratios);

    int n = stats.size();
    long[] x = new long[n];
    double[] base = new double[n];
    double[] mean = new double[n];
    double[][] percentiles = new double[ratios.length][n];
    boolean sum = GroupFunction.SUM.equals(groupFunction);

    for (int i = 0; i < n; i++) {
      NumericBucketStat stat = stats.get(i);
      x[i] = stat.bucketEnd();

      if (stat.isEmpty()) {
        base[i] = Double.NaN;
        mean[i] = Double.NaN;
        for (int k = 0; k < ratios.length; k++) {
          percentiles[k][i] = Double.NaN;
        }
        continue;
      }

      base[i] = sum ? stat.sum() / normFactor : stat.avg();
      mean[i] = stat.avg();
      for (int k = 0; k < ratios.length; k++) {
        percentiles[k][i] = stat.count() >= minSamples[k]
            ? stat.percentiles()[k]
            : Double.NaN;
      }
    }

    if (sum) {
      return new NumericLoaded(bucketMs, x, "Sum", base, "Avg (raw)", mean, percentiles);
    }
    return new NumericLoaded(bucketMs, x, "Avg", base, null, null, percentiles);
  }

  private static CountLoaded loadCount(DStore dStore,
                                       String table,
                                       CProfile column,
                                       CompositeFilter filter,
                                       long begin,
                                       long end,
                                       long bucketMs,
                                       NormFunction normFunction) throws Exception {
    long bucketCount = Math.floorDiv(end - begin - 1, bucketMs) + 1;
    if (bucketCount > NumericBucketAggregator.MAX_BUCKETS) {
      throw new IllegalStateException("Too many buckets: " + bucketCount
                                          + " > " + NumericBucketAggregator.MAX_BUCKETS
                                          + ". Widen the bucket or narrow the time range.");
    }

    List<StackedColumn> columns =
        dStore.getStacked(table, column, ru.dimension.db.model.GroupFunction.COUNT,
                          filter, begin, end);

    int n = (int) bucketCount;
    long[] x = new long[n];
    double[] all = new double[n];
    Map<String, Long> totals = new HashMap<>();
    Map<Integer, Map<String, Integer>> bucketCounts = new HashMap<>();

    for (int i = 0; i < n; i++) {
      x[i] = begin + Math.min((long) (i + 1) * bucketMs, end - begin);
    }

    for (StackedColumn columnStat : columns) {
      Map<String, Integer> keyCount = columnStat.getKeyCount();
      if (keyCount == null || keyCount.isEmpty()) {
        continue;
      }

      long blockStart = Math.max(begin, Math.min(columnStat.getKey(), end - 1));
      int bucket = (int) ((blockStart - begin) / bucketMs);
      Map<String, Integer> bucketValues = bucketCounts.computeIfAbsent(bucket, key -> new HashMap<>());

      for (Map.Entry<String, Integer> entry : keyCount.entrySet()) {
        int value = entry.getValue() == null ? 0 : entry.getValue();
        all[bucket] += value;
        bucketValues.merge(entry.getKey(), value, Integer::sum);
        totals.merge(entry.getKey(), (long) value, Long::sum);
      }
    }

    List<String> top = totals.entrySet().stream()
        .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
        .limit(MAX_CLASSES)
        .map(Map.Entry::getKey)
        .toList();

    long grandTotal = totals.values().stream().mapToLong(Long::longValue).sum();
    Map<String, Long> topTotals = new LinkedHashMap<>();
    for (String className : top) {
      topTotals.put(className, totals.get(className));
    }

    Map<String, double[]> byClass = new LinkedHashMap<>();
    for (String className : top) {
      byClass.put(className, new double[n]);
    }

    for (Map.Entry<Integer, Map<String, Integer>> bucketEntry : bucketCounts.entrySet()) {
      int bucket = bucketEntry.getKey();
      for (String className : top) {
        Integer value = bucketEntry.getValue().get(className);
        if (value != null) {
          byClass.get(className)[bucket] = value;
        }
      }
    }

    for (int i = 0; i < n; i++) {
      Map<String, Integer> values = bucketCounts.get(i);
      if (values == null || values.isEmpty()) {
        all[i] = Double.NaN;
        for (double[] series : byClass.values()) {
          series[i] = Double.NaN;
        }
      }
    }

    double[] scale = bucketScale(x, begin, normFunction);
    for (int i = 0; i < n; i++) {
      all[i] = all[i] / scale[i];
    }
    for (double[] series : byClass.values()) {
      for (int i = 0; i < n; i++) {
        series[i] = series[i] / scale[i];
      }
    }

    return new CountLoaded(x, all, byClass, topTotals, grandTotal);
  }

  private static double[] bucketScale(long[] x, long begin, NormFunction normFunction) {
    long unitMs = unitMillis(normFunction);
    double[] scale = new double[x.length];
    long previous = begin;

    for (int i = 0; i < x.length; i++) {
      long width = Math.max(1L, x[i] - previous);
      scale[i] = unitMs <= 0 ? 1.0 : width / (double) unitMs;
      previous = x[i];
    }

    return scale;
  }

  static long unitMillis(NormFunction normFunction) {
    return switch (normFunction) {
      case SECOND -> 1000L;
      case MINUTE -> 60_000L;
      case HOUR -> 3_600_000L;
      case DAY -> 86_400_000L;
      case NONE -> 0L;
    };
  }
}
