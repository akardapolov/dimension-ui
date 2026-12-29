package ru.dimension.ui.component.module.chart.percentile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PercentileMathTest {

  @Test
  void meanIsCenteredUnderThePoint() {
    double[] series = new double[200];
    series[100] = 1;

    PercentileMath.Rolling rolling = PercentileMath.rolling(series, 120, new double[]{0.5});

    assertEquals(0.0, rolling.mean()[40], 1e-9);
    assertEquals(1.0 / 101, rolling.mean()[41], 1e-9);
    assertEquals(1.0 / 120, rolling.mean()[100], 1e-9);
    assertEquals(1.0 / 101, rolling.mean()[159], 1e-9);
    assertEquals(1.0 / 100, rolling.mean()[160], 1e-9);
    assertEquals(0.0, rolling.mean()[161], 1e-9);
  }

  @Test
  void centeredWindowIsSymmetric() {
    double[] series = new double[200];
    for (int i = 95; i < 105; i++) {
      series[i] = 10;
    }

    PercentileMath.Rolling rolling = PercentileMath.rolling(series, 41, new double[]{0.5});

    for (int i = 0; i < series.length; i++) {
      int mirror = series.length - 1 - i;
      assertEquals(rolling.mean()[i], rolling.mean()[mirror], 1e-9);
      assertEquals(rolling.percentiles()[0][i], rolling.percentiles()[0][mirror], 1e-9);
      assertEquals(rolling.sampleSize()[i], rolling.sampleSize()[mirror]);
    }
  }

  @Test
  void tooFewPointsGivesNoData() {
    PercentileMath.Rolling rolling = PercentileMath.rolling(new double[10], 30, new double[]{0.5});

    for (double value : rolling.percentiles()[0]) {
      assertTrue(Double.isNaN(value));
    }
    for (double value : rolling.mean()) {
      assertTrue(Double.isNaN(value));
    }
  }

  @Test
  void percentilesNeedEnoughSamplesInTheWindow() {
    double[] series = new double[120];
    for (int i = 0; i < series.length; i++) {
      series[i] = i;
    }

    PercentileMath.Rolling narrow = PercentileMath.rolling(series, 30, new double[]{0.5, 0.95, 0.99});

    assertEquals(30, narrow.sampleSize()[60]);
    assertEquals(59.0, narrow.percentiles()[0][60], 1e-9);
    assertEquals(73.0, narrow.percentiles()[1][60], 1e-9);
    assertTrue(Double.isNaN(narrow.percentiles()[2][60]));

    PercentileMath.Rolling wide = PercentileMath.rolling(series, 100, new double[]{0.5, 0.95, 0.99});

    assertEquals(100, wide.sampleSize()[60]);
    assertEquals(108.0, wide.percentiles()[2][60], 1e-9);
  }

  @Test
  void minSampleForMatchesNearestRankResolution() {
    assertEquals(10, PercentileMath.minSampleFor(0.90));
    assertEquals(20, PercentileMath.minSampleFor(0.95));
    assertEquals(100, PercentileMath.minSampleFor(0.99));
    assertEquals(2, PercentileMath.minSampleFor(0.50));
  }

  @Test
  void defaultWindowIsBounded() {
    assertEquals(20, PercentileMath.defaultWindow(10));
    assertEquals(20, PercentileMath.defaultWindow(100));
    assertEquals(30, PercentileMath.defaultWindow(300));
    assertEquals(60, PercentileMath.defaultWindow(3000));
  }

  @Test
  void gapBucketProducesNoOutputEvenWithFullWindow() {
    double[] series = new double[100];
    for (int i = 0; i < series.length; i++) {
      series[i] = 5;
    }
    series[50] = Double.NaN;

    PercentileMath.Rolling rolling = PercentileMath.rolling(series, 20, new double[]{0.5, 0.95});

    assertTrue(Double.isNaN(rolling.mean()[50]));
    assertTrue(Double.isNaN(rolling.percentiles()[0][50]));
    assertTrue(Double.isNaN(rolling.percentiles()[1][50]));
    assertTrue(Double.isNaN(rolling.mean()[45]));
    assertTrue(Double.isNaN(rolling.mean()[55]));
    assertEquals(5.0, rolling.mean()[30], 1e-9);
    assertEquals(5.0, rolling.percentiles()[0][70], 1e-9);
  }

  @Test
  void samplesNeverExceedTheWindow() {
    double[] series = new double[50];
    for (int i = 0; i < series.length; i++) {
      series[i] = i;
    }

    PercentileMath.Rolling rolling = PercentileMath.rolling(series, 20, new double[]{0.5});

    for (int size : rolling.sampleSize()) {
      assertFalse(size > 20);
    }
  }
}
