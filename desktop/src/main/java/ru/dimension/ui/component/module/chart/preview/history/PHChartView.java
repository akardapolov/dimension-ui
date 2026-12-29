package ru.dimension.ui.component.module.chart.preview.history;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionListener;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import lombok.Getter;
import lombok.extern.log4j.Log4j2;
import ru.dimension.ui.component.block.HistoryConfigBlock;
import ru.dimension.ui.component.broker.MessageBroker;
import ru.dimension.ui.component.module.base.BaseUnitView;
import ru.dimension.ui.component.module.preview.spi.PreviewMode;
import ru.dimension.ui.component.panel.FunctionPanel;
import ru.dimension.ui.component.panel.LegendPanel;
import ru.dimension.ui.component.panel.function.NormFunctionPanel;
import ru.dimension.ui.component.panel.function.TimeRangeFunctionPanel;
import ru.dimension.ui.component.panel.popup.action.ActionPanel;
import ru.dimension.ui.component.panel.popup.filter.FilterPanel;
import ru.dimension.ui.component.panel.range.HistoryRangePanel;
import ru.dimension.ui.helper.DetailsButtonHint;

@Log4j2
@Getter
public class PHChartView extends BaseUnitView {
  private final MessageBroker.Component component;

  private final FunctionPanel historyFunctionPanel;
  private final TimeRangeFunctionPanel historyTimeRangeFunctionPanel;
  private final NormFunctionPanel historyNormFunctionPanel;
  private final HistoryRangePanel historyRangePanel;
  private final LegendPanel historyLegendPanel;
  private final FilterPanel historyFilterPanel;
  private final ActionPanel historyActionPanel;
  private final JButton detailsButton;

  private final PreviewMode previewMode;

  private final HistoryConfigBlock historyConfigBlock;

  public PHChartView(MessageBroker.Component component, PreviewMode previewMode) {
    super(LayoutMode.CONFIG_CHART_ONLY);
    this.component = component;
    this.previewMode = previewMode;

    this.historyTimeRangeFunctionPanel = new TimeRangeFunctionPanel();
    this.historyNormFunctionPanel = new NormFunctionPanel();
    this.historyFunctionPanel = new FunctionPanel(getBoldLabel("Group: "), historyTimeRangeFunctionPanel, historyNormFunctionPanel);
    this.historyRangePanel = new HistoryRangePanel(getBoldLabel("Range: "));
    this.historyLegendPanel = new LegendPanel(getBoldLabel("Legend: "));
    this.historyFilterPanel = new FilterPanel(component);
    this.historyActionPanel = new ActionPanel(component);
    this.detailsButton = new JButton("Details");
    syncButtonSize(historyActionPanel.getButton(), detailsButton);

    this.historyConfigBlock = new HistoryConfigBlock(
        historyFunctionPanel,
        historyRangePanel,
        historyLegendPanel,
        historyActionPanel,
        detailsButton
    );

    getConfigPanel().setLayout(new BorderLayout());
    getConfigPanel().add(historyConfigBlock, BorderLayout.CENTER);

    getConfigChartSplitPane().setDividerLocation(historyConfigBlock.getPreferredSize().height);

    SwingUtilities.invokeLater(() -> {
      getConfigChartSplitPane().setDividerLocation(historyConfigBlock.getPreferredSize().height);
      log.info("Breakdown config block: pref={}, actual={}, divider={}",
               historyConfigBlock.getPreferredSize(),
               historyConfigBlock.getSize(),
               getConfigChartSplitPane().getDividerLocation());
    });
  }

  private JLabel getBoldLabel(String text) {
    JLabel label = new JLabel(text);
    label.setFont(label.getFont().deriveFont(Font.BOLD));
    return label;
  }

  @Override
  public Component getRootComponent() {
    return getConfigChartSplitPane();
  }

  public void setChartConfigState(boolean visible) {
    if (visible) {
      getConfigChartSplitPane().getTopComponent().setVisible(true);
      getConfigChartSplitPane().setDividerLocation(historyConfigBlock.getPreferredSize().height);
    } else {
      getConfigChartSplitPane().getTopComponent().setVisible(false);
      getConfigChartSplitPane().setDividerLocation(0);
    }
    getConfigChartSplitPane().revalidate();
    getConfigChartSplitPane().repaint();
  }

  public void setDetailsButtonAction(ActionListener listener) {
    detailsButton.addActionListener(listener);
  }

  public void highlightDetailsButton() {
    DetailsButtonHint.show(detailsButton);
  }

  private void syncButtonSize(JButton actionButton, JButton detailsButton) {
    Dimension actionSize = actionButton.getPreferredSize();
    Dimension detailsSize = detailsButton.getPreferredSize();
    Dimension sameSize = new Dimension(
        Math.max(actionSize.width, detailsSize.width),
        Math.max(actionSize.height, detailsSize.height)
    );
    actionButton.setPreferredSize(sameSize);
    detailsButton.setPreferredSize(sameSize);
  }
}