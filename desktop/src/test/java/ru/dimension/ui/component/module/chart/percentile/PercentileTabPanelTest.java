package ru.dimension.ui.component.module.chart.percentile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Component;
import java.awt.Container;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CombinedDomainXYPlot;
import org.jfree.chart.plot.XYPlot;
import org.jfree.data.xy.XYDataset;
import org.junit.jupiter.api.Test;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.output.NumericBucketStat;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.function.TimeRangeFunction;

class PercentileTabPanelTest {

  private final CProfile column = new CProfile(1, 2, "VALUE", "DOUBLE", 0, null);

  @Test
  void panelBuildsChartForNumericMetric() throws Exception {
    DStore dStore = mock(DStore.class);

    NumericBucketStat stat = new NumericBucketStat(
        0, 60000, 2, 30.0, 10.0, 20.0, 15.0, new double[]{10, 20, 20, 20});

    when(dStore.getNumericBucketStats(eq("t"), eq(column), isNull(), eq(0L), eq(60000L),
                                      eq(60000L), any(double[].class)))
        .thenReturn(List.of(stat));

    PercentileTabPanel panel = createPanel(dStore, GroupFunction.SUM);

    assertNotNull(awaitTopPlot(panel));
    SwingUtilities.invokeAndWait(panel::removeNotify);
  }

  @Test
  void sumIsPlottedInTheTopChart() throws Exception {
    DStore dStore = mock(DStore.class);

    NumericBucketStat stat = new NumericBucketStat(
        0, 60000, 20, 210.0, 1.0, 20.0, 10.5, new double[]{10, 18, 19, 20});

    when(dStore.getNumericBucketStats(eq("t"), eq(column), isNull(), eq(0L), eq(60000L),
                                      eq(60000L), any(double[].class)))
        .thenReturn(List.of(stat));

    PercentileTabPanel panel = createPanel(dStore, GroupFunction.SUM);
    XYPlot top = awaitTopPlot(panel);

    assertNotNull(top);
    XYDataset dataset = top.getDataset();
    assertEquals(1, dataset.getSeriesCount());
    assertEquals(3.5, dataset.getYValue(0, 0), 1e-9);
    assertEquals("Sum/s", dataset.getSeriesKey(0));
    assertTrue(top.getRangeAxis().getUpperBound() >= 3.5);

    SwingUtilities.invokeAndWait(panel::removeNotify);
  }

  private PercentileTabPanel createPanel(DStore dStore, GroupFunction groupFunction) throws Exception {
    Metric metric = new Metric();
    metric.setYAxis(column);
    metric.setGroupFunction(groupFunction);
    metric.setTimeRangeFunction(TimeRangeFunction.MINUTE);

    PercentileTabPanel[] holder = new PercentileTabPanel[1];
    SwingUtilities.invokeAndWait(() -> holder[0] =
        new PercentileTabPanel(dStore, "t", metric, 0, 60000, Map.of(), null));
    return holder[0];
  }

  private static XYPlot awaitTopPlot(PercentileTabPanel panel) throws Exception {
    XYPlot[] top = new XYPlot[1];

    for (int attempt = 0; attempt < 400; attempt++) {
      SwingUtilities.invokeAndWait(() -> {
        ChartPanel chartPanel = findChartPanel(panel);
        if (chartPanel != null) {
          JFreeChart chart = chartPanel.getChart();
          CombinedDomainXYPlot combined = (CombinedDomainXYPlot) chart.getPlot();
          top[0] = (XYPlot) combined.getSubplots().getFirst();
        }
      });

      XYPlot plot = top[0];
      if (plot != null && plot.getDataset() != null && plot.getDataset().getSeriesCount() > 0) {
        return plot;
      }
      Thread.sleep(25);
    }

    return null;
  }

  private static ChartPanel findChartPanel(Component component) {
    if (component instanceof ChartPanel chartPanel) {
      return chartPanel;
    }
    if (component instanceof Container container) {
      for (Component child : container.getComponents()) {
        ChartPanel found = findChartPanel(child);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }
}
