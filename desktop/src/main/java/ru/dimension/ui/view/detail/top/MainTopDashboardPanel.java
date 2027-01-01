package ru.dimension.ui.view.detail.top;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.stream.Collectors;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.JViewport;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import lombok.extern.log4j.Log4j2;
import org.jdesktop.swingx.JXTable;
import org.jdesktop.swingx.JXTitledSeparator;
import org.painlessgridbag.PainlessGridBag;
import ru.dimension.db.core.DStore;
import ru.dimension.db.exception.BeginEndWrongOrderException;
import ru.dimension.db.exception.GanttColumnNotSupportedException;
import ru.dimension.db.exception.SqlColMetadataException;
import ru.dimension.db.model.filter.CompositeFilter;
import ru.dimension.db.model.output.GanttColumnCount;
import ru.dimension.db.model.output.GanttColumnSum;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.helper.FilterHelper;
import ru.dimension.ui.helper.GUIHelper;
import ru.dimension.ui.helper.PGHelper;
import ru.dimension.ui.helper.ProgressBarHelper;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.gantt.DrawingScale;
import ru.dimension.ui.model.gantt.GanttColumn;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.model.view.SeriesType;
import ru.dimension.ui.view.table.row.Rows.ColumnRow;

@Log4j2
public class MainTopDashboardPanel extends GanttPanel implements ListSelectionListener {

  private final DStore dStore;
  private final ScheduledExecutorService executorService;
  private final Metric metric;
  private final SeriesType seriesType;

  private final Map<CProfile, LinkedHashSet<String>> topMapSelected;

  public MainTopDashboardPanel(DStore dStore,
                               ScheduledExecutorService executorService,
                               TableInfo tableInfo,
                               Metric metric,
                               CProfile cProfile,
                               long begin,
                               long end,
                               Map<String, Color> seriesColorMap,
                               SeriesType seriesType,
                               Map<CProfile, LinkedHashSet<String>> topMapSelected) {
    super(tableInfo, cProfile, begin, end, seriesColorMap);

    this.dStore = dStore;
    this.executorService = executorService;
    this.metric = metric;
    this.seriesType = seriesType;
    this.topMapSelected = topMapSelected;

    super.columnTable.table().getSelectionModel().addListSelectionListener(this);

    this.jSplitPane.add(super.columnTable.scrollPane(), JSplitPane.LEFT);
    this.jSplitPane.add(this.dimensionTop(), JSplitPane.RIGHT);

    this.setLayout(new BorderLayout());
    this.add(this.jSplitPane, BorderLayout.CENTER);
  }

  private JPanel dimensionTop() {
    JPanel jPanel = new JPanel();
    PainlessGridBag gbl = new PainlessGridBag(jPanel, PGHelper.getPGConfig(), false);

    gbl.row()
        .cell(new JXTitledSeparator("Dimension")).fillX();

    gbl.row()
        .cellXYRemainder(loadDimensionTop()).fillXY();

    gbl.done();

    return jPanel;
  }

  public void refreshAuto(long newBegin, long newEnd) {
    this.begin = newBegin;
    this.end = newEnd;

    executorService.submit(() -> {
      try {
        JXTable table = columnTable.table();
        int viewRow = table.getSelectedRow();

        if (viewRow >= 0) {
          int modelRow = table.convertRowIndexToModel(viewRow);
          ColumnRow selectedItem = columnTable.model().itemAt(modelRow);
          if (selectedItem != null) {
            refreshSelectedDimension(selectedItem.getName());
            return;
          }
        }

        refreshAllDimensions();
      } catch (Exception exception) {
        log.catching(exception);
      }
    });
  }

  private void refreshSelectedDimension(String colName) {
    SwingUtilities.invokeLater(() ->
        GUIHelper.addToJSplitPane(jSplitPane, ProgressBarHelper.createProgressBar("Loading, please wait..."),
                                  JSplitPane.RIGHT, DIVIDER_LOCATION));

    try {
      CProfile firstLevelGroupBy = tableInfo.getCProfiles().stream()
          .filter(f -> f.getColName().equalsIgnoreCase(colName))
          .findFirst()
          .orElseThrow();

      List<GanttColumn> ganttColumnList = loadGanttData(firstLevelGroupBy);

      DrawingScale drawingScale = new DrawingScale();

      JXTable jxTable = loadGantt(firstLevelGroupBy, ganttColumnList, seriesColorMap, drawingScale, 100, 23);

      SwingUtilities.invokeLater(() ->
          GUIHelper.addToJSplitPane(jSplitPane, GUIHelper.getJScrollPane(jxTable), JSplitPane.RIGHT, 200));

    } catch (Exception exception) {
      log.catching(exception);
    }
  }

  private void refreshAllDimensions() {
    SwingUtilities.invokeLater(() ->
        GUIHelper.addToJSplitPane(jSplitPane, ProgressBarHelper.createProgressBar("Loading, please wait..."),
                                  JSplitPane.RIGHT, DIVIDER_LOCATION));

    try {
      JPanel dimensionPanel = dimensionTop();

      SwingUtilities.invokeLater(() ->
          GUIHelper.addToJSplitPane(jSplitPane, dimensionPanel, JSplitPane.RIGHT, DIVIDER_LOCATION));

    } catch (Exception exception) {
      log.catching(exception);
    }
  }

  protected JScrollPane loadDimensionTop() {
    final JPanel[] panel = {new JPanel()};

    List<JScrollPane> jScrollPaneList = new ArrayList<>();

    try {
      Optional.ofNullable(tableInfo.getDimensionColumnList())
          .orElse(Collections.emptyList())
          .forEach(colName -> {
            try {
              CProfile firstLevelGroupBy = tableInfo.getCProfiles().stream()
                  .filter(f -> f.getColName().equalsIgnoreCase(colName))
                  .findFirst()
                  .orElseThrow();

              List<GanttColumn> ganttColumnList = loadGanttData(firstLevelGroupBy);

              DrawingScale drawingScale = new DrawingScale();

              JXTable jxTable = loadGantt(firstLevelGroupBy, ganttColumnList, seriesColorMap, drawingScale, 5, 20);
              jScrollPaneList.add(GUIHelper.getJScrollPane(jxTable));

            } catch (Exception exception) {
              log.catching(exception);
            }
          });

      if (!jScrollPaneList.isEmpty()) {
        int columns = 3;
        int rows = (int) Math.ceil((double) jScrollPaneList.size() / columns);

        panel[0] = new JPanel(new GridLayout(rows, columns));

        for (JScrollPane pane : jScrollPaneList) {
          panel[0].add(pane);
        }
      }

      panel[0].repaint();

    } catch (Exception exception) {
      log.catching(exception);
    }

    JScrollPane scrollPane = new JScrollPane(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
    scrollPane.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
    scrollPane.setViewportView(panel[0]);
    scrollPane.setVerticalScrollBar(scrollPane.getVerticalScrollBar());

    return scrollPane;
  }

  @Override
  public void valueChanged(ListSelectionEvent e) {
    ListSelectionModel listSelectionModel = (ListSelectionModel) e.getSource();

    if (!e.getValueIsAdjusting()) {
      if (listSelectionModel.isSelectionEmpty()) {
        log.info("Clearing query fields");
      } else {
        int viewRow = columnTable.table().getSelectedRow();
        if (viewRow < 0) return;

        int modelRow = columnTable.table().convertRowIndexToModel(viewRow);
        ColumnRow selectedItem = columnTable.model().itemAt(modelRow);

        String colName = selectedItem.getName();

        executorService.submit(() -> {
          GUIHelper.addToJSplitPane(jSplitPane, ProgressBarHelper.createProgressBar("Loading, please wait..."),
                                    JSplitPane.RIGHT, DIVIDER_LOCATION);

          try {
            CProfile firstLevelGroupBy = tableInfo.getCProfiles().stream()
                .filter(f -> f.getColName().equalsIgnoreCase(colName))
                .findFirst()
                .orElseThrow();

            List<GanttColumn> ganttColumnList = loadGanttData(firstLevelGroupBy);

            DrawingScale drawingScale = new DrawingScale();

            JXTable jxTable = loadGantt(firstLevelGroupBy, ganttColumnList, seriesColorMap, drawingScale, 100, 23);

            GUIHelper.addToJSplitPane(jSplitPane, GUIHelper.getJScrollPane(jxTable), JSplitPane.RIGHT, 200);

          } catch (Exception exception) {
            log.catching(exception);
          }
        });

        log.info("Selected column: " + colName);
      }
    }
  }

  private List<GanttColumn> loadGanttData(CProfile firstLevelGroupBy)
      throws BeginEndWrongOrderException, GanttColumnNotSupportedException, SqlColMetadataException {

    if (GroupFunction.COUNT.equals(metric.getGroupFunction())) {
      if (SeriesType.CUSTOM.equals(seriesType) && topMapSelected != null) {

        CompositeFilter compositeFilter = FilterHelper.toCompositeFilter(topMapSelected);

        return convertGanttColumns(dStore.getGanttCount(tableInfo.getTableName(),
                                                        firstLevelGroupBy,
                                                        cProfile,
                                                        compositeFilter,
                                                        begin,
                                                        end));
      } else {
        return convertGanttColumns(dStore.getGanttCount(tableInfo.getTableName(),
                                                        firstLevelGroupBy,
                                                        cProfile,
                                                        null,
                                                        begin,
                                                        end));
      }
    } else {
      if (SeriesType.CUSTOM.equals(seriesType) && topMapSelected != null) {

        CompositeFilter compositeFilter = FilterHelper.toCompositeFilter(topMapSelected);

        return convertSumToGanttColumns(dStore.getGanttSum(tableInfo.getTableName(),
                                                           firstLevelGroupBy,
                                                           cProfile,
                                                           compositeFilter,
                                                           begin,
                                                           end));
      } else {
        return convertSumToGanttColumns(dStore.getGanttSum(tableInfo.getTableName(),
                                                           firstLevelGroupBy,
                                                           cProfile,
                                                           null,
                                                           begin,
                                                           end));
      }
    }
  }

  private List<GanttColumn> convertSumToGanttColumns(List<GanttColumnSum> sumColumns) {
    return sumColumns.stream()
        .map(sc -> {
          GanttColumn gc = new GanttColumn();
          gc.setKey(sc.getKey());
          gc.setGantt(new HashMap<>(Map.of(cProfile.getColName(), sc.getValue())));
          return gc;
        })
        .collect(Collectors.toList());
  }

  private List<GanttColumn> convertGanttColumns(List<GanttColumnCount> ganttColumns) {
    return ganttColumns.stream()
        .map(gc -> GanttColumn.builder()
            .key(gc.getKey())
            .gantt(gc.getGantt().entrySet().stream()
                       .collect(Collectors.toMap(
                           Map.Entry::getKey,
                           e -> e.getValue().doubleValue())))
            .build())
        .collect(Collectors.toList());
  }
}
