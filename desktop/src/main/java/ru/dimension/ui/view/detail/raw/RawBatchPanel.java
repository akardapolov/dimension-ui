package ru.dimension.ui.view.detail.raw;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingWorker;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.di.ServiceLocator;
import ru.dimension.ui.helper.ColorHelper;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.state.ChartKey;

@Log4j2
public class RawBatchPanel extends JPanel {

  private static final int PAGE_SIZE = 20;
  private static final int COLUMN_GAP = 8;
  private static final int NAME_HEIGHT = 18;
  private static final Color GRID_COLOR = new Color(190, 190, 190);

  private record Value(String key, double amount, Color color) {
  }

  private record ColumnData(String name, List<Value> values) {
  }

  private record BatchData(long from, long to, String summary, List<ColumnData> columns) {
  }

  private record Batch(long key, long tail) {
  }

  private record LoadedBatch(Batch batch, BatchData data) {
  }

  private record RefreshResult(List<Batch> next, List<Batch> removed, List<LoadedBatch> added,
                               long begin, long end) {
  }

  private final ChartKey chartKey;
  private final DStore dStore;
  private final TableInfo tableInfo;
  private final CProfile cProfile;
  private final Metric metric;
  private volatile long begin;
  private volatile long end;
  private final Map<String, Color> seriesColorMap;
  private final ColorHelper colorHelper = ServiceLocator.get(ColorHelper.class);

  private final JPanel list = new JPanel();
  private final List<Batch> batches = new ArrayList<>();
  private final Map<Batch, JComponent> batchNodes = new LinkedHashMap<>();
  private final AtomicBoolean loadInProgress = new AtomicBoolean(false);
  private JButton moreButton;
  private JLabel emptyLabel;
  private boolean columnsHeaderAdded = false;

  public RawBatchPanel(ChartKey chartKey,
                       DStore dStore,
                       TableInfo tableInfo,
                       CProfile cProfile,
                       Metric metric,
                       long begin,
                       long end,
                       Map<String, Color> seriesColorMap) {
    super(new BorderLayout());
    this.chartKey = chartKey;
    this.dStore = dStore;
    this.tableInfo = tableInfo;
    this.cProfile = cProfile;
    this.metric = metric;
    this.begin = begin;
    this.end = end;
    this.seriesColorMap = seriesColorMap;

    list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));

    JScrollPane scroll = new JScrollPane(list);
    scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    scroll.getVerticalScrollBar().setUnitIncrement(16);
    add(scroll, BorderLayout.CENTER);

    loadPage();
  }

  public void refreshAuto(long newBegin, long newEnd) {
    if (!loadInProgress.compareAndSet(false, true)) {
      return;
    }

    new SwingWorker<RefreshResult, Void>() {
      @Override
      protected RefreshResult doInBackground() throws Exception {
        List<Batch> next = computeBatches(newBegin, newEnd);
        Set<Batch> nextSet = new HashSet<>(next);
        Set<Batch> current = new HashSet<>(batches);

        List<Batch> removed = new ArrayList<>();
        for (Batch batch : batches) {
          if (!nextSet.contains(batch)) {
            removed.add(batch);
          }
        }

        List<LoadedBatch> added = new ArrayList<>();
        for (Batch batch : next) {
          if (!current.contains(batch)) {
            added.add(new LoadedBatch(batch, loadBatch(batch, newBegin, newEnd)));
          }
        }
        return new RefreshResult(next, removed, added, newBegin, newEnd);
      }

      @Override
      protected void done() {
        try {
          applyRefresh(get());
        } catch (Exception e) {
          log.error("Failed to refresh collector batches", e);
        } finally {
          loadInProgress.set(false);
        }
      }
    }.execute();
  }

  private void loadPage() {
    if (!loadInProgress.compareAndSet(false, true)) {
      return;
    }

    new SwingWorker<List<LoadedBatch>, Void>() {
      @Override
      protected List<LoadedBatch> doInBackground() throws Exception {
        if (batches.isEmpty()) {
          batches.addAll(computeBatches(begin, end));
        }
        List<LoadedBatch> page = new ArrayList<>();
        int to = Math.min(batchNodes.size() + PAGE_SIZE, batches.size());
        for (int i = batchNodes.size(); i < to; i++) {
          Batch batch = batches.get(i);
          page.add(new LoadedBatch(batch, loadBatch(batch, begin, end)));
        }
        return page;
      }

      @Override
      protected void done() {
        try {
          showPage(get());
        } catch (Exception e) {
          log.error("Failed to load collector batches", e);
          list.add(new JLabel("Failed to load collector batches"));
          refresh();
        } finally {
          loadInProgress.set(false);
        }
      }
    }.execute();
  }

  private void showPage(List<LoadedBatch> page) {
    if (batches.isEmpty()) {
      addEmptyLabel();
    }

    page.forEach(loaded -> addBatchNode(loaded.batch(), loaded.data()));
    updateMoreButton();
    refresh();
  }

  private void applyRefresh(RefreshResult result) {
    result.removed().forEach(this::removeBatchNode);

    batches.clear();
    batches.addAll(result.next());
    begin = result.begin();
    end = result.end();

    if (batches.isEmpty()) {
      removeColumnsHeader();
      addEmptyLabel();
    } else {
      removeEmptyLabel();
    }

    result.added().forEach(loaded -> addBatchNode(loaded.batch(), loaded.data()));
    updateMoreButton();
    refresh();
  }

  private List<Batch> computeBatches(long windowBegin, long windowEnd) throws Exception {
    List<Batch> result = new ArrayList<>();
    for (var block : dStore.getBlockKeyTailList(tableInfo.getTableName(), windowBegin, windowEnd)) {
      long from = Math.max(block.getKey(), windowBegin);
      long to = Math.min(block.getTail(), windowEnd);
      if (from <= to) {
        result.add(new Batch(block.getKey(), block.getTail()));
      }
    }
    result.sort((a, b) -> Long.compare(b.key(), a.key()));
    return result;
  }

  private BatchData loadBatch(Batch batch, long windowBegin, long windowEnd) {
    long from = Math.max(batch.key(), windowBegin);
    long to = Math.min(batch.tail(), windowEnd);
    List<ColumnData> columns = new ArrayList<>();
    for (CProfile column : resolveDimensionColumns()) {
      try {
        columns.add(new ColumnData(column.getColName(), loadValues(column, from, to)));
      } catch (Exception e) {
        log.error("Failed to load column {}", column.getColName(), e);
      }
    }
    return new BatchData(from, to, buildSummary(from, to), columns);
  }

  private void addBatchNode(Batch batch, BatchData data) {
    if (!columnsHeaderAdded) {
      columnsHeaderAdded = true;
      list.add(buildColumnsHeader(data.columns()), 0);
    }

    int index = batchInsertIndex(batch);
    JComponent node = buildBatchNode(data);
    batchNodes.put(batch, node);
    list.add(node, index);
  }

  private void removeBatchNode(Batch batch) {
    JComponent node = batchNodes.remove(batch);
    if (node != null) {
      list.remove(node);
    }
  }

  private int batchInsertIndex(Batch batch) {
    int index = columnsHeaderAdded ? 1 : 0;
    for (Map.Entry<Batch, JComponent> entry : batchNodes.entrySet()) {
      if (entry.getKey().key() < batch.key()) {
        break;
      }
      index++;
    }
    return index;
  }

  private void addEmptyLabel() {
    if (emptyLabel != null) {
      return;
    }
    emptyLabel = new JLabel("No collector batches in selected range");
    list.add(emptyLabel);
  }

  private void removeEmptyLabel() {
    if (emptyLabel != null) {
      list.remove(emptyLabel);
      emptyLabel = null;
    }
  }

  private void removeColumnsHeader() {
    if (columnsHeaderAdded) {
      list.remove(0);
      columnsHeaderAdded = false;
    }
  }

  private void updateMoreButton() {
    int hidden = batches.size() - batchNodes.size();
    if (hidden > 0) {
      if (moreButton == null) {
        moreButton = new JButton("Show more (" + hidden + ")");
        moreButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        moreButton.addActionListener(e -> {
          refresh();
          loadPage();
        });
        list.add(moreButton);
      } else {
        moreButton.setText("Show more (" + hidden + ")");
      }
    } else if (moreButton != null) {
      list.remove(moreButton);
      moreButton = null;
    }
  }

  private List<Value> loadValues(CProfile column, long from, long to) throws Exception {
    List<Value> values = new ArrayList<>();

    if (isCount()) {
      for (var item : dStore.getGanttCount(tableInfo.getTableName(), column, cProfile, null, from, to)) {
        double amount = 0;
        for (Object count : item.getGantt().values()) {
          amount += ((Number) count).doubleValue();
        }
        String key = String.valueOf(item.getKey());
        values.add(new Value(key, amount, countColor(column, key)));
      }
    } else {
      Color color = color(cProfile.getColName());
      for (var item : dStore.getGanttSum(tableInfo.getTableName(), column, cProfile, null, from, to)) {
        double amount = ((Number) item.getValue()).doubleValue();
        values.add(new Value(String.valueOf(item.getKey()), amount, color));
      }
    }

    values.sort(Comparator.comparingDouble(Value::amount).reversed());
    return values;
  }

  private Color countColor(CProfile column, String key) {
    if (column.getColName().equals(cProfile.getColName())
        && seriesColorMap != null && seriesColorMap.containsKey(key)) {
      return seriesColorMap.get(key);
    }
    return color(key);
  }

  private Color color(String name) {
    return colorHelper.getColor(chartKey.getProfileTaskQueryKey().getColorProfileName(), name);
  }

  private JComponent buildBatchNode(BatchData batch) {
    JPanel node = new JPanel();
    node.setLayout(new BoxLayout(node, BoxLayout.Y_AXIS));
    node.setAlignmentX(Component.LEFT_ALIGNMENT);
    node.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(0, 0, 1, 0, GRID_COLOR),
        BorderFactory.createEmptyBorder(4, 4, 8, 4)));

    JButton toggle = new JButton("\u25B6");
    toggle.setBorderPainted(false);
    toggle.setContentAreaFilled(false);

    JLabel time = new JLabel(new SimpleDateFormat("dd.MM.yyyy HH:mm:ss").format(new Date(batch.from())));
    time.setFont(time.getFont().deriveFont(Font.BOLD));

    JPanel header = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
    header.setAlignmentX(Component.LEFT_ALIGNMENT);
    header.add(toggle);
    header.add(time);
    header.add(new JLabel(batch.summary()));
    node.add(header);
    node.add(buildColumnsRow(batch.columns()));

    JPanel details = new JPanel(new BorderLayout());
    details.setAlignmentX(Component.LEFT_ALIGNMENT);
    details.setVisible(false);
    node.add(details);

    toggle.addActionListener(e -> {
      boolean expand = !details.isVisible();
      if (expand && details.getComponentCount() == 0) {
        JLabel rawLabel = new JLabel("Raw");
        rawLabel.setFont(rawLabel.getFont().deriveFont(Font.BOLD));
        details.add(rawLabel, BorderLayout.NORTH);
        details.add(new RawDataDashboardPanel(dStore, tableInfo, cProfile, batch.from(), batch.to(), false,
                                              isCount() ? seriesColorMap : null),
                    BorderLayout.CENTER);
      }
      details.setVisible(expand);
      toggle.setText(expand ? "\u25BC" : "\u25B6");
      capNodeHeight(node);
      refresh();
    });

    capNodeHeight(node);
    return node;
  }

  private void capNodeHeight(JPanel node) {
    node.setMaximumSize(new Dimension(Integer.MAX_VALUE, node.getPreferredSize().height));
  }

  private JComponent buildColumnsRow(List<ColumnData> columns) {
    JPanel row = new JPanel(new GridLayout(1, Math.max(columns.size(), 1), COLUMN_GAP, 0));
    row.setAlignmentX(Component.LEFT_ALIGNMENT);
    columns.forEach(column -> row.add(buildColumn(column)));
    return row;
  }

  private JComponent buildColumnsHeader(List<ColumnData> columns) {
    JPanel row = new JPanel(new GridLayout(1, Math.max(columns.size(), 1), COLUMN_GAP, 0));
    row.setAlignmentX(Component.LEFT_ALIGNMENT);
    row.setBorder(BorderFactory.createEmptyBorder(4, 4, 0, 4));
    for (ColumnData column : columns) {
      JLabel name = new JLabel(column.name());
      name.setFont(name.getFont().deriveFont(Font.BOLD));
      name.setPreferredSize(new Dimension(0, NAME_HEIGHT));
      name.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 1, GRID_COLOR));
      row.add(name);
    }
    row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
    return row;
  }

  private JComponent buildColumn(ColumnData column) {
    List<HorizontalDistributionBar.Segment> segments = column.values().stream()
        .map(value -> new HorizontalDistributionBar.Segment(value.key(), value.amount(), value.color()))
        .toList();

    HorizontalDistributionBar bar = new HorizontalDistributionBar(segments);
    bar.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, GRID_COLOR));
    return bar;
  }

  private String buildSummary(long from, long to) {
    try {
      var data = dStore.getRawDataAll(tableInfo.getTableName(), from, to);
      return "rows: " + data.size();
    } catch (Exception e) {
      log.warn("Failed to build batch summary", e);
      return "";
    }
  }

  private List<CProfile> resolveDimensionColumns() {
    List<CProfile> result = new ArrayList<>();
    if (isCount()) {
      result.add(cProfile);
    }

    List<CProfile> available = tableInfo.getCProfiles().stream()
        .filter(p -> !p.getCsType().isTimeStamp())
        .toList();

    if (tableInfo.getDimensionColumnList() != null) {
      for (String name : tableInfo.getDimensionColumnList()) {
        available.stream()
            .filter(p -> p.getColName().equals(name))
            .filter(p -> result.stream().noneMatch(r -> r.getColName().equals(name)))
            .findFirst()
            .ifPresent(result::add);
      }
    }

    if (result.isEmpty()) {
      available.stream()
          .filter(p -> !p.getColName().equals(cProfile.getColName()))
          .findFirst()
          .ifPresent(result::add);
    }
    return result;
  }

  private boolean isCount() {
    return GroupFunction.COUNT.equals(metric.getGroupFunction());
  }

  private void refresh() {
    revalidate();
    repaint();
  }
}
