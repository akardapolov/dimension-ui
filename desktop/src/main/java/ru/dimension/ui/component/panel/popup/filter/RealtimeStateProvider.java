package ru.dimension.ui.component.panel.popup.filter;

import java.awt.Color;
import java.util.Map;
import ru.dimension.ui.model.chart.ChartRange;

public interface RealtimeStateProvider {
  ChartRange provideCurrentRange();
  Map<String, Color> provideCurrentSeriesColorMap();
}