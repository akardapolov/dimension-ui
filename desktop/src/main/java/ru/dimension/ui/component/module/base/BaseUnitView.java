package ru.dimension.ui.component.module.base;

import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.Optional;
import javax.swing.*;
import lombok.Getter;
import ru.dimension.ui.component.module.api.UnitView;
import ru.dimension.ui.helper.ChartSettingsHelper;
import ru.dimension.ui.helper.GUIHelper;
import ru.dimension.ui.model.config.ChartUISettings;

public class BaseUnitView implements UnitView {

  public enum LayoutMode {
    CONFIG_CHART_DETAIL, // on top: config; on bottom: chart+detail
    CONFIG_CHART_ONLY    // on top: config; on bottom: chart (without detail)
  }

  @Getter
  private final JPanel configPanel = new JPanel(new BorderLayout());
  private final HeightPanel chartPanel = new HeightPanel();
  private final HeightPanel detailPanel = new HeightPanel();

  @Getter
  private final JSplitPane chartDetailSplitPane;
  @Getter
  private final JSplitPane configChartSplitPane;
  private final LayoutMode layoutMode;

  private int chartHeight = -1;
  private int chartDetailSplitPercent = -1;
  private double chartShare = 0.6;
  private boolean dividerPending = true;

  public BaseUnitView(LayoutMode layoutMode) {
    this.layoutMode = layoutMode;

    chartPanel.setMinimumSize(new Dimension(0, 0));
    detailPanel.setMinimumSize(new Dimension(0, 0));

    configChartSplitPane = createBaseSplitPane(32);
    chartDetailSplitPane = createChartDetailSplitPane(250);
    configChartSplitPane.setMinimumSize(new Dimension(0, 0));
    chartDetailSplitPane.setMinimumSize(new Dimension(0, 0));

    if (layoutMode == LayoutMode.CONFIG_CHART_DETAIL) {
      chartDetailSplitPane.setTopComponent(chartPanel);
      chartDetailSplitPane.setBottomComponent(detailPanel);
      configChartSplitPane.setTopComponent(configPanel);
      configChartSplitPane.setBottomComponent(chartDetailSplitPane);
    } else {
      configChartSplitPane.setTopComponent(configPanel);
      configChartSplitPane.setBottomComponent(chartPanel);
    }

    chartDetailSplitPane.addComponentListener(new ComponentAdapter() {
      @Override
      public void componentResized(ComponentEvent e) {
        applyChartDetailDivider();
      }
    });

    applyHeightSettings();
  }

  private JSplitPane createBaseSplitPane(int divider) {
    JSplitPane splitPane = GUIHelper.getJSplitPane(JSplitPane.VERTICAL_SPLIT, 10, divider);
    splitPane.setDividerLocation(divider);
    splitPane.setResizeWeight(0.0);
    return splitPane;
  }

  private JSplitPane createChartDetailSplitPane(int divider) {
    JSplitPane splitPane = GUIHelper.getJSplitPane(JSplitPane.VERTICAL_SPLIT, 10, divider);
    splitPane.setDividerLocation(divider);
    splitPane.setResizeWeight(0.7);
    return splitPane;
  }

  public void applyHeightSettings() {
    applyHeightSettings(ChartSettingsHelper.loadChartUISettings());
  }

  public void applyHeightSettings(ChartUISettings settings) {
    ChartUISettings effective = settings == null ? new ChartUISettings() : settings;
    int newChartHeight = clampChartHeight(effective.getChartHeight());
    int newSplitPercent = clampSplitPercent(effective.getChartDetailSplitPercent());
    boolean changed = newChartHeight != chartHeight || newSplitPercent != chartDetailSplitPercent;

    chartHeight = newChartHeight;
    chartDetailSplitPercent = newSplitPercent;
    chartShare = newSplitPercent / 100.0;

    if (layoutMode == LayoutMode.CONFIG_CHART_DETAIL) {
      chartPanel.setFixedHeight(-1);
      detailPanel.setFixedHeight(-1);
      chartDetailSplitPane.setResizeWeight(chartShare);
      dividerPending = true;
      applyChartDetailDivider();
    } else {
      chartPanel.setFixedHeight(chartHeight);
      detailPanel.setFixedHeight(-1);
    }

    if (changed) {
      configChartSplitPane.revalidate();
      configChartSplitPane.repaint();
    }
  }

  @Override
  public JPanel getChartPanel() {
    return chartPanel;
  }

  public void applyChartDetailDivider() {
    if (layoutMode != LayoutMode.CONFIG_CHART_DETAIL || !dividerPending) {
      return;
    }
    Component bottom = chartDetailSplitPane.getBottomComponent();
    if (chartDetailSplitPane.getHeight() <= 0 || bottom == null || !bottom.isVisible()) {
      return;
    }
    chartDetailSplitPane.setDividerLocation(chartShare);
    dividerPending = false;
  }

  private static int clampChartHeight(int height) {
    return Math.max(ChartUISettings.MIN_CHART_HEIGHT,
                    Math.min(ChartUISettings.MAX_CHART_HEIGHT, height));
  }

  private static int clampSplitPercent(int percent) {
    return Math.max(ChartUISettings.MIN_CHART_DETAIL_SPLIT_PERCENT,
                    Math.min(ChartUISettings.MAX_CHART_DETAIL_SPLIT_PERCENT, percent));
  }

  @Override
  public Component getRootComponent() {
    return configChartSplitPane;
  }

  @Override
  public Optional<JPanel> getDetailPanel() {
    return layoutMode == LayoutMode.CONFIG_CHART_DETAIL ? Optional.of(detailPanel) : Optional.empty();
  }

  @Override
  public void setDetailVisible(boolean visible) {
    if (layoutMode == LayoutMode.CONFIG_CHART_DETAIL) {
      chartDetailSplitPane.getBottomComponent().setVisible(visible);
      chartDetailSplitPane.resetToPreferredSizes();
      dividerPending = true;
      applyChartDetailDivider();
      chartDetailSplitPane.revalidate();
      chartDetailSplitPane.repaint();
    }
  }

  private static final class HeightPanel extends JPanel {

    private int fixedHeight = -1;

    HeightPanel() {
      super(new BorderLayout());
    }

    void setFixedHeight(int height) {
      fixedHeight = height;
      revalidate();
    }

    @Override
    public Dimension getPreferredSize() {
      Dimension preferred = super.getPreferredSize();
      if (fixedHeight > 0) {
        preferred.height = fixedHeight;
      }
      return preferred;
    }
  }
}
