package ru.dimension.ui.component.module.chart.percentile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.output.NumericBucketStat;
import ru.dimension.db.model.output.StackedColumn;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.util.NumericBucketAggregator;
import ru.dimension.ui.component.module.chart.percentile.PercentileTabLoader.CountLoaded;
import ru.dimension.ui.component.module.chart.percentile.PercentileTabLoader.NumericLoaded;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.function.NormFunction;
import ru.dimension.ui.model.function.PercentileFunction;

class PercentileTabLoaderTest {

  private final CProfile column = new CProfile(1, 2, "VALUE", "DOUBLE", 0, null);

  @Test
  void numericLoaderKeepsEmptyBucketsAsNaN() throws Exception {
    DStore dStore = mock(DStore.class);

    NumericBucketStat empty = new NumericBucketStat(
        0, 1000, 0, 0.0, Double.NaN, Double.NaN, Double.NaN,
        new double[]{Double.NaN, Double.NaN, Double.NaN, Double.NaN});
    NumericBucketStat filled = new NumericBucketStat(
        1000, 2000, 2, 30.0, 10.0, 20.0, 15.0, new double[]{10, 20, 20, 20});

    when(dStore.getNumericBucketStats(eq("t"), eq(column), isNull(), eq(0L), eq(2000L),
                                      eq(1000L), any(double[].class)))
        .thenReturn(List.of(empty, filled));

    NumericLoaded loaded = (NumericLoaded) PercentileTabLoader.load(
        dStore, "t", column, GroupFunction.AVG, NormFunction.SECOND, null, 0, 2000, 1000);

    assertArrayEquals(new long[]{1000, 2000}, loaded.x());
    assertEquals("Avg", loaded.baseLabel());
    assertNull(loaded.meanLabel());
    assertTrue(Double.isNaN(loaded.base()[0]));
    assertEquals(15.0, loaded.base()[1], 1e-9);
    assertEquals(10.0, loaded.percentiles()[0][1], 1e-9);
    assertTrue(Double.isNaN(loaded.percentiles()[1][1]));
    assertTrue(Double.isNaN(loaded.percentiles()[2][1]));
    assertTrue(Double.isNaN(loaded.percentiles()[3][1]));
    assertTrue(Double.isNaN(loaded.percentiles()[0][0]));
  }

  @Test
  void numericLoaderHidesPercentilesThatTheBucketCannotResolve() throws Exception {
    DStore dStore = mock(DStore.class);

    NumericBucketStat filled = new NumericBucketStat(
        0, 1000, 20, 210.0, 1.0, 20.0, 10.5, new double[]{10, 18, 19, 20});

    when(dStore.getNumericBucketStats(eq("t"), eq(column), isNull(), eq(0L), eq(1000L),
                                      eq(1000L), any(double[].class)))
        .thenReturn(List.of(filled));

    NumericLoaded loaded = (NumericLoaded) PercentileTabLoader.load(
        dStore, "t", column, GroupFunction.AVG, NormFunction.SECOND, null, 0, 1000, 1000);

    assertArrayEquals(new double[]{10, 18, 19}, new double[]{
        loaded.percentiles()[0][0], loaded.percentiles()[1][0], loaded.percentiles()[2][0]}, 1e-9);
    assertTrue(Double.isNaN(loaded.percentiles()[3][0]));
  }

  @Test
  void sumIsNormalizedPerSecondWhileAverageStaysRaw() throws Exception {
    DStore dStore = mock(DStore.class);

    NumericBucketStat filled = new NumericBucketStat(
        0, 60000, 2, 30.0, 10.0, 20.0, 15.0, new double[]{10, 20, 20, 20});

    when(dStore.getNumericBucketStats(eq("t"), eq(column), isNull(), eq(0L), eq(60000L),
                                      eq(60000L), any(double[].class)))
        .thenReturn(List.of(filled));

    NumericLoaded loaded = (NumericLoaded) PercentileTabLoader.load(
        dStore, "t", column, GroupFunction.SUM, NormFunction.SECOND, null, 0, 60000, 60000);

    assertEquals("Sum", loaded.baseLabel());
    assertEquals("Avg (raw)", loaded.meanLabel());
    assertEquals(0.5, loaded.base()[0], 1e-9);
    assertEquals(15.0, loaded.mean()[0], 1e-9);
  }

  @Test
  void sumStaysPerBucketWhenNormIsNone() throws Exception {
    DStore dStore = mock(DStore.class);

    NumericBucketStat filled = new NumericBucketStat(
        0, 60000, 2, 30.0, 10.0, 20.0, 15.0, new double[]{10, 20, 20, 20});

    when(dStore.getNumericBucketStats(eq("t"), eq(column), isNull(), eq(0L), eq(60000L),
                                      eq(60000L), any(double[].class)))
        .thenReturn(List.of(filled));

    NumericLoaded loaded = (NumericLoaded) PercentileTabLoader.load(
        dStore, "t", column, GroupFunction.SUM, NormFunction.NONE, null, 0, 60000, 60000);

    assertEquals(30.0, loaded.base()[0], 1e-9);
  }

  @Test
  void sumComesFromTheRealBucketAggregator() throws Exception {
    NumericBucketAggregator aggregator = new NumericBucketAggregator(
        0, 1000, 1000, PercentileFunction.ratios());
    for (int i = 1; i <= 20; i++) {
      aggregator.accept(i * 10L, i);
    }

    DStore dStore = mock(DStore.class);
    when(dStore.getNumericBucketStats(eq("t"), eq(column), isNull(), eq(0L), eq(1000L),
                                      eq(1000L), any(double[].class)))
        .thenReturn(aggregator.finish());

    NumericLoaded loaded = (NumericLoaded) PercentileTabLoader.load(
        dStore, "t", column, GroupFunction.SUM, NormFunction.SECOND, null, 0, 1000, 1000);

    assertEquals(210.0, loaded.base()[0], 1e-9);
    assertEquals(10.5, loaded.mean()[0], 1e-9);
    assertEquals(10.0, loaded.percentiles()[0][0], 1e-9);
    assertEquals(18.0, loaded.percentiles()[1][0], 1e-9);
    assertEquals(19.0, loaded.percentiles()[2][0], 1e-9);
    assertTrue(Double.isNaN(loaded.percentiles()[3][0]));
  }

  @Test
  void countLoaderBuildsRatesAndTopClasses() throws Exception {
    DStore dStore = mock(DStore.class);

    StackedColumn first = StackedColumn.builder()
        .key(500)
        .tail(600)
        .keyCount(Map.of("A", 4, "B", 2))
        .build();
    StackedColumn second = StackedColumn.builder()
        .key(3000)
        .tail(3100)
        .keyCount(Map.of("A", 6))
        .build();
    StackedColumn third = StackedColumn.builder()
        .key(5200)
        .tail(5300)
        .keyCount(Map.of("A", 2, "C", 5))
        .build();

    when(dStore.getStacked(eq("t"), eq(column), eq(ru.dimension.db.model.GroupFunction.COUNT),
                           isNull(), eq(0L), eq(6000L)))
        .thenReturn(List.of(first, second, third));

    CountLoaded loaded = (CountLoaded) PercentileTabLoader.load(
        dStore, "t", column, GroupFunction.COUNT, NormFunction.SECOND, null, 0, 6000, 2000);

    assertArrayEquals(new long[]{2000, 4000, 6000}, loaded.x());
    assertArrayEquals(new double[]{3, 3, 3.5}, loaded.all(), 1e-9);
    assertArrayEquals(new double[]{2, 3, 1}, loaded.byClass().get("A"), 1e-9);
    assertArrayEquals(new double[]{1, 0, 0}, loaded.byClass().get("B"), 1e-9);
    assertArrayEquals(new double[]{0, 0, 2.5}, loaded.byClass().get("C"), 1e-9);
    assertEquals(12L, loaded.totals().get("A"));
    assertEquals(2L, loaded.totals().get("B"));
    assertEquals(5L, loaded.totals().get("C"));
    assertEquals(19L, loaded.total());
  }

  @Test
  void countLoaderKeepsRawCountsWhenNormIsNone() throws Exception {
    DStore dStore = mock(DStore.class);

    StackedColumn block = StackedColumn.builder()
        .key(500)
        .tail(600)
        .keyCount(Map.of("A", 4))
        .build();

    when(dStore.getStacked(eq("t"), eq(column), eq(ru.dimension.db.model.GroupFunction.COUNT),
                           isNull(), eq(0L), eq(2000L)))
        .thenReturn(List.of(block));

    CountLoaded loaded = (CountLoaded) PercentileTabLoader.load(
        dStore, "t", column, GroupFunction.COUNT, NormFunction.NONE, null, 0, 2000, 2000);

    assertArrayEquals(new double[]{4}, loaded.all(), 1e-9);
  }

  @Test
  void countLoaderUsesTheShorterLastBucketWidth() throws Exception {
    DStore dStore = mock(DStore.class);

    StackedColumn block = StackedColumn.builder()
        .key(4100)
        .tail(4200)
        .keyCount(Map.of("A", 4))
        .build();

    when(dStore.getStacked(eq("t"), eq(column), eq(ru.dimension.db.model.GroupFunction.COUNT),
                           isNull(), eq(0L), eq(5000L)))
        .thenReturn(List.of(block));

    CountLoaded loaded = (CountLoaded) PercentileTabLoader.load(
        dStore, "t", column, GroupFunction.COUNT, NormFunction.SECOND, null, 0, 5000, 2000);

    assertArrayEquals(new long[]{2000, 4000, 5000}, loaded.x());
    assertTrue(Double.isNaN(loaded.all()[0]));
    assertTrue(Double.isNaN(loaded.all()[1]));
    assertEquals(4, loaded.all()[2], 1e-9);
  }

  @Test
  void countLoaderMasksBucketsWithoutRowsAsNaN() throws Exception {
    DStore dStore = mock(DStore.class);

    StackedColumn first = StackedColumn.builder()
        .key(500)
        .tail(600)
        .keyCount(Map.of("A", 4))
        .build();
    StackedColumn third = StackedColumn.builder()
        .key(4500)
        .tail(4600)
        .keyCount(Map.of("A", 2))
        .build();

    when(dStore.getStacked(eq("t"), eq(column), eq(ru.dimension.db.model.GroupFunction.COUNT),
                           isNull(), eq(0L), eq(6000L)))
        .thenReturn(List.of(first, third));

    CountLoaded loaded = (CountLoaded) PercentileTabLoader.load(
        dStore, "t", column, GroupFunction.COUNT, NormFunction.NONE, null, 0, 6000, 2000);

    assertEquals(4, loaded.all()[0], 1e-9);
    assertTrue(Double.isNaN(loaded.all()[1]));
    assertEquals(2, loaded.all()[2], 1e-9);
    assertEquals(4, loaded.byClass().get("A")[0], 1e-9);
    assertTrue(Double.isNaN(loaded.byClass().get("A")[1]));
    assertEquals(2, loaded.byClass().get("A")[2], 1e-9);
  }
}
