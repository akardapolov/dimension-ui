package ru.dimension.ui.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.awt.Color;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.XYPlot;
import org.junit.jupiter.api.Test;
import ru.dimension.ui.component.chart.StackedChart;
import ru.dimension.ui.model.config.ChartUISettings;
import ru.dimension.ui.model.data.CategoryTableXYDatasetRealTime;

class StackedChartUISettingsTest {

  private StackedChart createStackedChart() {
    CategoryTableXYDatasetRealTime dataset = new CategoryTableXYDatasetRealTime();
    DateAxis dateAxis = new DateAxis();
    JFreeChart chart = ChartFactory.createStackedXYAreaChart("title",
        "x", "y", dataset,
        PlotOrientation.VERTICAL, dateAxis,
        true, true, false);
    ChartPanel panel = new ChartPanel(chart, true, true, true, false, true);
    StackedChart stackedChart = new StackedChart(panel, null);
    stackedChart.initialize();
    return stackedChart;
  }

  @Test
  public void defaultSettingsApplyToAxis() {
    StackedChart stackedChart = createStackedChart();
    stackedChart.applyAxisSettings(new ChartUISettings());

    XYPlot plot = (XYPlot) stackedChart.getChartPanel().getChart().getPlot();
    NumberAxis rangeAxis = (NumberAxis) plot.getRangeAxis();
    assertNotNull(rangeAxis, "range axis should be a NumberAxis");

    assertEquals(50.0, rangeAxis.getFixedDimension());
    assertNotNull(rangeAxis.getNumberFormatOverride());
  }

  @Test
  public void axisSettingsSurviveDomainAxisReplacement() {
    StackedChart stackedChart = createStackedChart();
    stackedChart.applyAxisSettings(new ChartUISettings());

    // History range (>12 hours) triggers replacement of the domain axis
    stackedChart.setDateAxis(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000,
                            System.currentTimeMillis());

    XYPlot plot = (XYPlot) stackedChart.getChartPanel().getChart().getPlot();
    NumberAxis rangeAxis = (NumberAxis) plot.getRangeAxis();
    assertEquals(50.0, rangeAxis.getFixedDimension());
    assertNotNull(rangeAxis.getNumberFormatOverride());
  }

}
