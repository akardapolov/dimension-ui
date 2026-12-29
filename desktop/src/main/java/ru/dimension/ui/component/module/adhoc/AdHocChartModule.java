package ru.dimension.ui.component.module.adhoc;

import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import lombok.Getter;
import lombok.extern.log4j.Log4j2;
import org.jdesktop.swingx.JXTaskPane;
import ru.dimension.db.core.DStore;
import ru.dimension.ui.component.model.ChartLegendState;
import ru.dimension.ui.component.module.adhoc.chart.AdHocChartModel;
import ru.dimension.ui.component.module.adhoc.chart.AdHocChartPresenter;
import ru.dimension.ui.component.module.adhoc.chart.AdHocChartView;
import ru.dimension.ui.component.module.adhoc.chart.unit.AdHocHistoryUnitView;
import ru.dimension.ui.helper.PGHelper;
import ru.dimension.ui.model.AdHocKey;
import ru.dimension.ui.model.chart.ChartRange;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.model.info.gui.ChartInfo;
import ru.dimension.ui.model.view.RangeHistory;

@Log4j2
public class AdHocChartModule extends JXTaskPane {

  private final AdHocChartModel model;
  @Getter
  private final AdHocChartView view;
  @Getter
  private final AdHocChartPresenter presenter;
  private final AdHocHistoryUnitView historyUnitView;
  private int fillHeight = -1;

  public AdHocChartModule(AdHocKey adHocKey,
                          Metric metric,
                          QueryInfo queryInfo,
                          ChartInfo chartInfo,
                          TableInfo tableInfo,
                          DStore dStore) {
    this.model = new AdHocChartModel(adHocKey, metric, queryInfo, chartInfo, tableInfo, dStore);
    this.historyUnitView = new AdHocHistoryUnitView();
    this.view = new AdHocChartView(this.historyUnitView);
    this.presenter = new AdHocChartPresenter(model, this.historyUnitView);

    ((JComponent) getContentPane()).setBorder(BorderFactory.createEmptyBorder());

    this.setAnimated(false);
  }

  public Runnable initializeUI() {
    presenter.initializeChart();
    return () -> PGHelper.cellXYRemainder(this, view.getPanel(), 1, false);
  }

  public void setFillHeight(int height) {
    if (fillHeight != height) {
      fillHeight = height;
      revalidate();
    }
  }

  @Override
  public Dimension getPreferredSize() {
    Dimension preferred = super.getPreferredSize();
    if (fillHeight > 0 && !isCollapsed()) {
      return new Dimension(preferred.width, fillHeight);
    }
    return preferred;
  }

  public void applyDividersOnce() {
    historyUnitView.applyChartDetailDivider();
  }

  public void handleLegendChange(ChartLegendState chartLegendState) {
    presenter.handleLegendChange(ChartLegendState.SHOW.equals(chartLegendState));
  }

  public void updateHistoryRange(RangeHistory range) {
    this.presenter.updateHistoryRange(range);
  }

  public void updateHistoryCustomRange(ChartRange range) {
    this.presenter.updateHistoryCustomRange(range);
  }

  public void refreshAxisSettings() {
    this.presenter.refreshAxisSettings();
    historyUnitView.applyHeightSettings();
  }
}