package ru.dimension.ui.component.module.chart.percentile;

import ru.dimension.db.util.PercentileUtil;

public final class PercentileMath {

  public static final int MIN_RELIABLE_SAMPLE = 20;

  private PercentileMath() {
  }

  public static int minSampleFor(double p) {
    return (int) Math.ceil(1.0 / (1.0 - p) - 1e-9);
  }

  public static int defaultWindow(int points) {
    return Math.max(MIN_RELIABLE_SAMPLE, Math.min(60, points / 10));
  }

  public record Rolling(double[] mean, double[][] percentiles, int[] sampleSize, int window) {
  }

  public static Rolling rolling(double[] series, int window, double[] ps) {
    int n = series.length;
    int w = Math.max(MIN_RELIABLE_SAMPLE, window);
    int half = w / 2;

    double[] mean = new double[n];
    double[][] percentiles = new double[ps.length][n];
    int[] sizes = new int[n];
    double[] buffer = new double[w];
    int[] minSamples = new int[ps.length];

    for (int k = 0; k < ps.length; k++) {
      minSamples[k] = minSampleFor(ps[k]);
    }

    for (int i = 0; i < n; i++) {
      int from = Math.max(0, i - half);
      int to = Math.min(n - 1, i + w - 1 - half);
      int size = 0;
      double sum = 0;

      for (int j = from; j <= to; j++) {
        double value = series[j];
        if (!Double.isNaN(value)) {
          buffer[size++] = value;
          sum += value;
        }
      }

      sizes[i] = size;

      if (Double.isNaN(series[i])) {
        mean[i] = Double.NaN;
        for (double[] row : percentiles) {
          row[i] = Double.NaN;
        }
        continue;
      }

      if (size < MIN_RELIABLE_SAMPLE) {
        mean[i] = Double.NaN;
        for (double[] row : percentiles) {
          row[i] = Double.NaN;
        }
        continue;
      }

      mean[i] = sum / size;
      double[] values = PercentileUtil.computeAll(buffer, size, ps);
      for (int k = 0; k < ps.length; k++) {
        percentiles[k][i] = size >= minSamples[k] ? values[k] : Double.NaN;
      }
    }

    return new Rolling(mean, percentiles, sizes, w);
  }
}
