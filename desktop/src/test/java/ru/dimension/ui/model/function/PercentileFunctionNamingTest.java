package ru.dimension.ui.model.function;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PercentileFunctionNamingTest {

  @Test
  public void labelsAndRatios() {
    assertEquals("P50", PercentileFunction.P50.label());
    assertEquals("P90", PercentileFunction.P90.label());
    assertEquals("P95", PercentileFunction.P95.label());
    assertEquals("P99", PercentileFunction.P99.label());

    assertEquals(0.50, PercentileFunction.P50.ratio());
    assertEquals(0.90, PercentileFunction.P90.ratio());
    assertEquals(0.95, PercentileFunction.P95.ratio());
    assertEquals(0.99, PercentileFunction.P99.ratio());

    assertArrayEquals(new double[]{0.50, 0.90, 0.95, 0.99}, PercentileFunction.ratios());
  }
}
