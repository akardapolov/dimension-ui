package ru.dimension.ui.model.function;

public enum PercentileFunction {
  P50("P50", 0.50),
  P90("P90", 0.90),
  P95("P95", 0.95),
  P99("P99", 0.99);

  private final String label;
  private final double ratio;

  PercentileFunction(String label, double ratio) {
    this.label = label;
    this.ratio = ratio;
  }

  public String label() {
    return label;
  }

  public double ratio() {
    return ratio;
  }

  public static double[] ratios() {
    PercentileFunction[] values = values();
    double[] ratios = new double[values.length];
    for (int i = 0; i < values.length; i++) {
      ratios[i] = values[i].ratio;
    }
    return ratios;
  }
}
