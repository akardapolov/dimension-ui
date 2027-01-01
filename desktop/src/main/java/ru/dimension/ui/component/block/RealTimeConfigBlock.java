package ru.dimension.ui.component.block;

import static ru.dimension.ui.laf.LafColorGroup.CHART_PANEL;

import java.awt.Component;
import java.util.List;
import javax.swing.JButton;
import javax.swing.border.EtchedBorder;
import ru.dimension.ui.component.block.base.AbstractConfigBlock;
import ru.dimension.ui.component.panel.CollectStatusPanel;
import ru.dimension.ui.component.panel.FunctionPanel;
import ru.dimension.ui.component.panel.LegendPanel;
import ru.dimension.ui.component.panel.popup.action.ActionPanel;
import ru.dimension.ui.component.panel.popup.filter.FilterPanel;
import ru.dimension.ui.component.panel.range.RealTimeRangePanel;
import ru.dimension.ui.laf.LaF;

public class RealTimeConfigBlock extends AbstractConfigBlock {

  private RealTimeConfigBlock(Spec spec) {
    super(spec);
    setBorder(new EtchedBorder());
    LaF.setBackgroundConfigPanel(CHART_PANEL, this);
  }

  public RealTimeConfigBlock(FunctionPanel functionPanel,
                             RealTimeRangePanel realTimePanel,
                             LegendPanel legendPanel,
                             FilterPanel filterPanel,
                             ActionPanel actionPanel,
                             CollectStatusPanel collectStatusPanel) {
    this(createSpec(
        functionPanel,
        realTimePanel,
        legendPanel,
        List.of(filterPanel, actionPanel),
        null,
        collectStatusPanel
    ));
  }

  public RealTimeConfigBlock(FunctionPanel functionPanel,
                             RealTimeRangePanel realTimePanel,
                             LegendPanel legendPanel,
                             FilterPanel filterPanel,
                             ActionPanel actionPanel) {
    this(functionPanel, realTimePanel, legendPanel, filterPanel, actionPanel, (JButton) null);
  }

  public RealTimeConfigBlock(FunctionPanel functionPanel,
                             RealTimeRangePanel realTimePanel,
                             LegendPanel legendPanel,
                             FilterPanel filterPanel,
                             ActionPanel actionPanel,
                             JButton detailsButton) {
    this(createSpec(
        functionPanel,
        realTimePanel,
        legendPanel,
        List.of(filterPanel, actionPanel),
        detailsButton,
        null
    ));
  }

  public RealTimeConfigBlock(FunctionPanel functionPanel,
                             RealTimeRangePanel realTimePanel,
                             LegendPanel legendPanel,
                             FilterPanel filterPanel,
                             ActionPanel actionPanel,
                             JButton detailsButton,
                             CollectStatusPanel collectStatusPanel) {
    this(createSpec(
        functionPanel,
        realTimePanel,
        legendPanel,
        List.of(filterPanel, actionPanel),
        detailsButton,
        collectStatusPanel
    ));
  }

  public RealTimeConfigBlock(FunctionPanel functionPanel,
                             RealTimeRangePanel realTimePanel,
                             LegendPanel legendPanel,
                             ActionPanel actionPanel,
                             JButton detailsButton,
                             CollectStatusPanel collectStatusPanel) {
    this(createSpec(
        functionPanel,
        realTimePanel,
        legendPanel,
        List.of(actionPanel),
        detailsButton,
        collectStatusPanel
    ));
  }

  public RealTimeConfigBlock(FunctionPanel functionPanel,
                             RealTimeRangePanel realTimePanel,
                             LegendPanel legendPanel,
                             CollectStatusPanel collectStatusPanel) {
    this(createSpec(
        functionPanel,
        realTimePanel,
        legendPanel,
        List.of(),
        null,
        collectStatusPanel
    ));
  }

  public RealTimeConfigBlock(FunctionPanel functionPanel,
                             RealTimeRangePanel realTimePanel,
                             LegendPanel legendPanel) {
    this(createSpec(
        functionPanel,
        realTimePanel,
        legendPanel,
        List.of(),
        null,
        null
    ));
  }

  public RealTimeConfigBlock(FunctionPanel functionPanel,
                             RealTimeRangePanel realTimePanel,
                             LegendPanel legendPanel,
                             ActionPanel actionPanel,
                             JButton detailsButton) {
    this(createSpec(
        functionPanel,
        realTimePanel,
        legendPanel,
        List.of(actionPanel),
        detailsButton,
        null
    ));
  }

  private static Spec createSpec(FunctionPanel functionPanel,
                                 RealTimeRangePanel realTimePanel,
                                 LegendPanel legendPanel,
                                 List<Component> rightItems,
                                 JButton detailsButton,
                                 CollectStatusPanel collectStatusPanel) {
    Spec.SpecBuilder builder = Spec.builder()
        .leftItems(List.of(
            Item.builder().component(functionPanel).weightx(2.0 / 15).build(),
            Item.builder().component(realTimePanel).weightx(2.0 / 15).build(),
            Item.builder().component(legendPanel).weightx(1.0 / 15).build()
        ))
        .rightItems(rightItems)
        .trailing(detailsButton);
    if (collectStatusPanel != null) {
      builder.trailingFill(collectStatusPanel);
    }
    return builder.build();
  }
}
