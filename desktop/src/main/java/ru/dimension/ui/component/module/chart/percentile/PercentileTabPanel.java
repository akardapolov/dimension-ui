package ru.dimension.ui.component.module.chart.percentile;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.event.HierarchyEvent;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.ResourceBundle;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import lombok.extern.log4j.Log4j2;
import org.jfree.chart.ChartMouseEvent;
import org.jfree.chart.ChartMouseListener;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.Axis;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.entity.ChartEntity;
import org.jfree.chart.entity.LegendItemEntity;
import org.jfree.chart.plot.CombinedDomainXYPlot;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYItemRenderer;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;
import ru.dimension.db.core.DStore;
import ru.dimension.db.exception.SqlColMetadataException;
import ru.dimension.db.model.filter.CompositeFilter;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.component.chart.HelperChart;
import ru.dimension.ui.component.module.chart.percentile.PercentileTabLoader.CountLoaded;
import ru.dimension.ui.component.module.chart.percentile.PercentileTabLoader.Loaded;
import ru.dimension.ui.component.module.chart.percentile.PercentileTabLoader.NumericLoaded;
import ru.dimension.ui.helper.FilterHelper;
import ru.dimension.ui.helper.ProgressBarHelper;
import ru.dimension.ui.component.panel.popup.base.ConfigPopupPanel;
import ru.dimension.ui.view.detail.raw.RawDataFilterStrip;
import ru.dimension.ui.model.chart.ChartRange;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.function.GroupFunction;
import ru.dimension.ui.model.function.NormFunction;
import ru.dimension.ui.model.function.PercentileFunction;
import ru.dimension.ui.prompt.Internationalization;

@Log4j2
public class PercentileTabPanel extends JPanel {

  private static final String CARD_LOADING = "loading";
  private static final String CARD_CHART = "chart";
  private static final String CARD_MESSAGE = "message";
  private static final double[] RATIOS = PercentileFunction.ratios();

  private static final Color NOTE_BACKGROUND = new Color(0xFFF7C2);
  private static final Color NOTE_BORDER = new Color(0xE6C96A);

  private static final Color BASE_COLOR = new Color(0x1976D2);
  private static final Color MEAN_COLOR = new Color(0x9E9E9E);
  private static final Map<String, Color> PERCENTILE_COLORS = Map.of(
      "P50", new Color(0x2E7D32),
      "P90", new Color(0xF9A825),
      "P95", new Color(0xEF6C00),
      "P99", new Color(0xC62828));
  private static final BasicStroke SOLID = new BasicStroke(1.8f);
  private static final BasicStroke HIGHLIGHT = new BasicStroke(3.4f);
  private static final BasicStroke DASHED =
      new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{6f, 4f}, 0f);
  private static final BasicStroke DASHED_HIGHLIGHT =
      new BasicStroke(2.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{6f, 4f}, 0f);

  private final DStore dStore;
  private final String tableName;
  private final CProfile cProfile;
  private final GroupFunction groupFunction;
  private final NormFunction normFunction;
  private final long begin;
  private final long end;
  private final long bucketMs;
  private final Map<CProfile, LinkedHashSet<String>> topMapSelected;
  private final Consumer<String> classPinListener;
  private final ResourceBundle bundle;

  private final CardLayout cards = new CardLayout();
  private final JPanel center = new JPanel(cards);
  private final JLabel messageLabel = new JLabel("", SwingConstants.CENTER);
  private final JLabel windowHint = new JLabel("");
  private final JLabel noteLabel = new JLabel();
  private final RawDataFilterStrip classStrip = new RawDataFilterStrip();
  private final ConfigPopupPanel settingsPopup = new ConfigPopupPanel(this::createSettingsContent,
      "Settings >>", "Settings <<");
  private final JSpinner windowSpinner = new JSpinner(new SpinnerNumberModel(60, 60, 86_400, 60));
  private final DateAxis dateAxis = new DateAxis();
  private final XYPlot topPlot = newPlot();
  private final XYPlot bottomPlot = newPlot();

  private SwingWorker<Loaded, Void> worker;
  private CountLoaded count;
  private String pinnedClass;
  private String hoveredKey;
  private final Set<String> classKeys = new LinkedHashSet<>();
  private boolean updatingStrip;

  public PercentileTabPanel(DStore dStore,
                            String tableName,
                            Metric metric,
                            long begin,
                            long end,
                            Map<CProfile, LinkedHashSet<String>> topMapSelected,
                            Consumer<String> classPinListener) {
    this.dStore = dStore;
    this.tableName = tableName;
    this.cProfile = metric.getYAxis();
    this.groupFunction = metric.getSafeGroupFunction();
    this.normFunction = Objects.requireNonNullElse(metric.getNormFunction(), NormFunction.SECOND);
    this.begin = begin;
    this.end = end;
    this.topMapSelected = copyOf(topMapSelected);
    this.classPinListener = classPinListener;
    this.bundle = Internationalization.getInternationalizationBundle();
    this.bucketMs = Math.max(1L, (long) Math.ceil(HelperChart.calculateRange(
        metric, new ChartRange(begin, end), HelperChart.MAX_POINTS_PER_GRAPH)));

    setLayout(new BorderLayout());
    buildToolbar();
    buildCenter();

    windowSpinner.addChangeListener(e -> renderCount());

    addHierarchyListener(e -> {
      if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
        pin(isShowing() ? pinnedClass : null);
      }
    });

    load();
  }

  private void buildToolbar() {
    JPanel bar = new JPanel(new BorderLayout(4, 0));
    bar.setOpaque(false);

    if (groupFunction == GroupFunction.COUNT) {
      classStrip.setSingleSelectionMode(true);
      classStrip.setFilterChangeListener(this::onClassFilterChanged);
      bar.add(classStrip, BorderLayout.CENTER);
    }

    bar.add(settingsPopup, BorderLayout.EAST);
    add(bar, BorderLayout.NORTH);
  }

  private void onClassFilterChanged(Set<String> keys) {
    if (updatingStrip) {
      return;
    }
    // empty selection == "All classes"; strip guarantees at most one key in single-selection mode
    String className = (keys == null || keys.isEmpty()) ? null : keys.iterator().next();
    if (!Objects.equals(className, pinnedClass)) {
      pinnedClass = className;
      pin(className);
      renderCount();
    }
  }

  private JPanel createSettingsContent() {
    JPanel panel = new JPanel();
    panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
    panel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

    if (groupFunction == GroupFunction.COUNT) {
      JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
      row.add(new JLabel(bundle.getString("percentilesTabWindow")));
      row.add(windowSpinner);
      panel.add(row);

      JPanel hintRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
      hintRow.add(windowHint);
      panel.add(hintRow);
      panel.add(Box.createVerticalStrut(4));
    }

    panel.add(createNoteCard());
    return panel;
  }

  private JPanel createNoteCard() {
    noteLabel.setVerticalAlignment(SwingConstants.TOP);
    noteLabel.setBackground(NOTE_BACKGROUND);
    noteLabel.setOpaque(true);
    noteLabel.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(NOTE_BORDER, 1),
        BorderFactory.createEmptyBorder(8, 8, 8, 8)));

    JPanel card = new JPanel(new BorderLayout());
    card.setOpaque(false);
    card.add(noteLabel, BorderLayout.CENTER);
    return card;
  }

  private void setNote(String note) {
    noteLabel.setText("<html><body style='width:380px'>" + escapeHtml(note) + "</body></html>");
    noteLabel.setToolTipText(note);
  }

  private static String escapeHtml(String text) {
    return text.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;");
  }

  private void buildCenter() {
    CombinedDomainXYPlot combined = new CombinedDomainXYPlot(dateAxis);
    combined.setGap(8.0);
    combined.add(topPlot, 1);
    combined.add(bottomPlot, 2);

    JFreeChart chart = new JFreeChart("", JFreeChart.DEFAULT_TITLE_FONT, combined, true);
    applyTheme(chart);

    ChartPanel chartPanel = new ChartPanel(chart, true, true, true, true, true);
    chartPanel.setMouseWheelEnabled(false);
    chartPanel.setMinimumDrawWidth(10);
    chartPanel.setMinimumDrawHeight(10);
    chartPanel.setMaximumDrawWidth(Integer.MAX_VALUE);
    chartPanel.setMaximumDrawHeight(Integer.MAX_VALUE);

    center.add(ProgressBarHelper.createProgressBar(bundle.getString("percentilesTabLoading")), CARD_LOADING);
    center.add(chartPanel, CARD_CHART);
    center.add(messageLabel, CARD_MESSAGE);
    add(center, BorderLayout.CENTER);

    chartPanel.addMouseListener(new java.awt.event.MouseAdapter() {
      @Override
      public void mouseExited(java.awt.event.MouseEvent event) {
        if (hoveredKey != null) {
          hoveredKey = null;
          applySeriesStyles();
          chartPanel.repaint();
        }
      }
    });

    chartPanel.addChartMouseListener(new ChartMouseListener() {
      @Override
      public void chartMouseClicked(ChartMouseEvent event) {
      }

      @Override
      public void chartMouseMoved(ChartMouseEvent event) {
        ChartEntity entity = event.getEntity();
        String key = null;
        if (entity instanceof LegendItemEntity legendItemEntity
            && legendItemEntity.getSeriesKey() != null) {
          key = String.valueOf(legendItemEntity.getSeriesKey());
        }

        if (!Objects.equals(key, hoveredKey)) {
          hoveredKey = key;
          applySeriesStyles();
          chartPanel.repaint();
        }
      }
    });
  }

  private void load() {
    cards.show(center, CARD_LOADING);
    final CompositeFilter filter = hasFilter() ? FilterHelper.toCompositeFilter(topMapSelected) : null;

    worker = new SwingWorker<>() {
      @Override
      protected Loaded doInBackground() throws Exception {
        return PercentileTabLoader.load(dStore, tableName, cProfile, groupFunction, normFunction,
                                        filter, begin, end, bucketMs);
      }

      @Override
      protected void done() {
        if (isCancelled()) {
          return;
        }
        try {
          onLoaded(get());
        } catch (ExecutionException e) {
          onFailed(e.getCause());
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        }
      }
    };
    worker.execute();
  }

  private boolean hasFilter() {
    return topMapSelected.values().stream()
        .anyMatch(values -> values != null && !values.isEmpty());
  }

  private void onLoaded(Loaded loaded) {
    switch (loaded) {
      case NumericLoaded numeric -> renderNumeric(numeric);
      case CountLoaded countLoaded -> {
        count = countLoaded;
        populateClassStrip(countLoaded);
        configureWindow(countLoaded.x().length);
        renderCount();
      }
    }
  }

  private void onFailed(Throwable throwable) {
    log.error("Percentile tab failed: table={}, column={}", tableName, cProfile.getColName(), throwable);

    String message;
    if (throwable instanceof IllegalStateException || throwable instanceof IllegalArgumentException) {
      message = throwable.getMessage();
    } else if (throwable instanceof UnsupportedOperationException) {
      message = bundle.getString("percentilesTabUnsupported");
    } else if (throwable instanceof SqlColMetadataException) {
      message = bundle.getString("percentilesTabUnsupportedType");
    } else {
      message = bundle.getString("percentilesTabLoadFailed");
    }

    messageLabel.setText(message);
    cards.show(center, CARD_MESSAGE);
  }

  private void renderNumeric(NumericLoaded numeric) {
    List<XYSeries> bottom = new ArrayList<>();
    if (numeric.meanLabel() != null) {
      bottom.add(series(numeric.meanLabel(), numeric.x(), numeric.mean()));
    }

    PercentileFunction[] functions = PercentileFunction.values();
    for (int k = 0; k < functions.length; k++) {
      bottom.add(series(functions[k].label(), numeric.x(), numeric.percentiles()[k]));
    }

    String note = new MessageFormat(bundle.getString("percentilesTabNoteNumeric"))
        .format(new Object[]{formatBucket(numeric.bucketMs()),
                             topLabel(numeric.baseLabel()),
                             bottomLabel()});

    String label = topLabel(numeric.baseLabel());
    show(label, bottomLabel(), List.of(series(label, numeric.x(), numeric.base())), bottom, note);
  }

  private void renderCount() {
    if (count == null) {
      return;
    }

    double[] source;
    if (pinnedClass == null) {
      source = count.all();
    } else {
      source = count.byClass().get(pinnedClass);
      if (source == null) {
        source = new double[count.x().length];
        java.util.Arrays.fill(source, Double.NaN);
      }
    }
    int window = windowBuckets((Integer) windowSpinner.getValue());
    PercentileMath.Rolling rolling = PercentileMath.rolling(source, window, RATIOS);

    String hint = "≈ " + formatDuration((long) rolling.window() * bucketMs);
    int p99Buckets = PercentileMath.minSampleFor(0.99);
    if (rolling.window() < p99Buckets) {
      hint += " · " + new MessageFormat(bundle.getString("percentilesTabP99Hint"))
          .format(new Object[]{p99Buckets, formatDuration((long) p99Buckets * bucketMs)});
    }
    windowHint.setText(hint);

    String baseLabel = pinnedClass == null
        ? bundle.getString("percentilesTabCountPerBucket")
        : new MessageFormat(bundle.getString("percentilesTabCountPerBucketClass"))
            .format(new Object[]{pinnedClass});
    List<XYSeries> bottom = new ArrayList<>();
    bottom.add(series(new MessageFormat(bundle.getString("percentilesTabMeanWindow"))
        .format(new Object[]{rolling.window()}), count.x(), rolling.mean()));

    PercentileFunction[] functions = PercentileFunction.values();
    for (int k = 0; k < functions.length; k++) {
      bottom.add(series(functions[k].label(), count.x(), rolling.percentiles()[k]));
    }

    int valid = 0;
    for (double value : rolling.mean()) {
      if (!Double.isNaN(value)) {
        valid++;
      }
    }

    String top = topLabel("Count");
    String label = pinnedClass == null ? top : top + ": " + pinnedClass;
    show(top, bottomLabel(), List.of(series(label, count.x(), source)), bottom,
         countNote(rolling.window(), valid, source.length));
  }

  private void configureWindow(int points) {
    int maxBuckets = Math.max(PercentileMath.MIN_RELIABLE_SAMPLE, points);
    int minSeconds = secondsFor(PercentileMath.MIN_RELIABLE_SAMPLE);
    int maxSeconds = secondsFor(maxBuckets);
    int value = Math.max(minSeconds,
                         Math.min(maxSeconds, secondsFor(PercentileMath.defaultWindow(points))));
    int step = (int) Math.max(1L, Math.round(bucketMs / 1000.0));

    windowSpinner.setModel(new SpinnerNumberModel(value, minSeconds, maxSeconds, step));
  }

  private int secondsFor(int buckets) {
    long seconds = Math.round(buckets * bucketMs / 1000.0);
    return (int) Math.max(1L, Math.min(seconds, Integer.MAX_VALUE / 2L));
  }

  private int windowBuckets(int seconds) {
    int maxBuckets = Math.max(PercentileMath.MIN_RELIABLE_SAMPLE, count.x().length);
    long buckets = Math.round(seconds * 1000.0 / bucketMs);
    return (int) Math.max(PercentileMath.MIN_RELIABLE_SAMPLE, Math.min(maxBuckets, buckets));
  }

  private String perUnit() {
    return switch (normFunction) {
      case SECOND -> "/s";
      case MINUTE -> "/min";
      case HOUR -> "/h";
      case DAY -> "/d";
      case NONE -> "/bucket";
    };
  }

  private String unitName() {
    return switch (normFunction) {
      case SECOND -> bundle.getString("percentilesTabUnitSecond");
      case MINUTE -> bundle.getString("percentilesTabUnitMinute");
      case HOUR -> bundle.getString("percentilesTabUnitHour");
      case DAY -> bundle.getString("percentilesTabUnitDay");
      case NONE -> bundle.getString("percentilesTabUnitBucket");
    };
  }

  private String topLabel(String base) {
    return GroupFunction.AVG.equals(groupFunction) ? base : base + perUnit();
  }

  private String bottomLabel() {
    return bundle.getString("percentilesTabBottomLabel");
  }

  private String bottomLabelFull() {
    return GroupFunction.COUNT.equals(groupFunction)
        ? new MessageFormat(bundle.getString("percentilesTabBottomRate"))
            .format(new Object[]{perUnit()})
        : bundle.getString("percentilesTabBottomRaw");
  }

  private String countNote(int window, int validPoints, int points) {
    StringBuilder note = new StringBuilder(
        new MessageFormat(bundle.getString("percentilesTabNoteCount"))
            .format(new Object[]{unitName(), window, formatDuration((long) window * bucketMs),
                              formatBucket(bucketMs), PercentileMath.MIN_RELIABLE_SAMPLE, "buckets in the window"}));

    if (validPoints == 0) {
      note.append(" ").append(new MessageFormat(bundle.getString("percentilesTabNoteCountEmpty"))
          .format(new Object[]{points}));
    }

    return note.toString();
  }

  private void show(String topLabel,
                    String bottomLabel,
                    List<XYSeries> top,
                    List<XYSeries> bottom,
                    String note) {
    XYSeriesCollection topDataset = new XYSeriesCollection();
    top.forEach(series -> {
      if (hasFiniteValue(series)) {
        topDataset.addSeries(series);
      }
    });

    XYSeriesCollection bottomDataset = new XYSeriesCollection();
    bottom.forEach(series -> {
      if (hasFiniteValue(series)) {
        bottomDataset.addSeries(series);
      }
    });

    if (topDataset.getSeriesCount() == 0 && bottomDataset.getSeriesCount() == 0) {
      messageLabel.setText(bundle.getString("percentilesTabNoData"));
      setNote(note);
      cards.show(center, CARD_MESSAGE);
      return;
    }

    topPlot.setDataset(topDataset);
    topPlot.getRangeAxis().setLabel(topLabel);
    bottomPlot.setDataset(bottomDataset);
    bottomPlot.getRangeAxis().setLabel(bottomLabel);
    bottomPlot.getRangeAxis().setToolTipText(bottomLabelFull());

    applySeriesStyles();

    dateAxis.setRange(new Date(begin), new Date(end));
    topPlot.getRangeAxis().configure();
    bottomPlot.getRangeAxis().configure();
    setNote(note);
    cards.show(center, CARD_CHART);
  }

  private void applySeriesStyles() {
    XYItemRenderer topRenderer = topPlot.getRenderer();
    for (int i = 0; i < topPlot.getDataset().getSeriesCount(); i++) {
      topRenderer.setSeriesPaint(i, BASE_COLOR);
      topRenderer.setSeriesStroke(i, isHovered(topPlot.getDataset().getSeriesKey(i)) ? HIGHLIGHT : SOLID);
    }

    XYItemRenderer bottomRenderer = bottomPlot.getRenderer();
    for (int i = 0; i < bottomPlot.getDataset().getSeriesCount(); i++) {
      Comparable<?> key = bottomPlot.getDataset().getSeriesKey(i);
      Color color = PERCENTILE_COLORS.get(String.valueOf(key));
      bottomRenderer.setSeriesPaint(i, color != null ? color : MEAN_COLOR);
      if (isHovered(key)) {
        bottomRenderer.setSeriesStroke(i, color != null ? HIGHLIGHT : DASHED_HIGHLIGHT);
      } else {
        bottomRenderer.setSeriesStroke(i, color != null ? SOLID : DASHED);
      }
    }
  }

  private boolean isHovered(Comparable<?> seriesKey) {
    return hoveredKey != null && hoveredKey.contentEquals(String.valueOf(seriesKey));
  }

  private void populateClassStrip(CountLoaded loaded) {
    Map<String, Color> colors = new LinkedHashMap<>();
    Map<String, Double> shares = new LinkedHashMap<>();

    int index = 0;
    for (String name : loaded.byClass().keySet()) {
      colors.put(name, classColor(index++));
      shares.put(name, loaded.total() == 0
          ? 0.0
          : 100.0 * loaded.totals().get(name) / loaded.total());
    }

    classKeys.clear();
    classKeys.addAll(colors.keySet());

    updatingStrip = true;
    try {
      classStrip.loadSeries(colors, shares);
      if (!classKeys.contains(pinnedClass)) {
        pinnedClass = null;
      }
      // nothing selected by default = "All classes"
      classStrip.setSelectedKeys(pinnedClass == null ? Set.of() : Set.of(pinnedClass));
    } finally {
      updatingStrip = false;
    }
  }

  private static Color classColor(int index) {
    if (index < 0) {
      return MEAN_COLOR;
    }
    return Color.getHSBColor((index * 0.137f) % 1.0f, 0.45f, 0.72f);
  }

  private void pin(String className) {
    if (classPinListener != null) {
      classPinListener.accept(className);
    }
  }

  @Override
  public void removeNotify() {
    if (worker != null) {
      worker.cancel(true);
    }
    if (pinnedClass != null) {
      pin(null);
    }
    super.removeNotify();
  }

  private static Map<CProfile, LinkedHashSet<String>> copyOf(Map<CProfile, LinkedHashSet<String>> source) {
    Map<CProfile, LinkedHashSet<String>> copy = new java.util.LinkedHashMap<>();
    if (source != null) {
      source.forEach((key, value) -> copy.put(
          key, value == null ? new LinkedHashSet<>() : new LinkedHashSet<>(value)));
    }
    return copy;
  }

  private static XYPlot newPlot() {
    NumberAxis yAxis = new NumberAxis();
    yAxis.setAutoRangeIncludesZero(true);
    yAxis.setLowerMargin(0.0);
    yAxis.setUpperMargin(0.1);
    return new XYPlot(new XYSeriesCollection(), null, yAxis, new XYLineAndShapeRenderer(true, false));
  }

  private static XYSeries series(String key, long[] x, double[] y) {
    XYSeries series = new XYSeries(key, false, true);
    int length = Math.min(x.length, y.length);
    for (int i = 0; i < length; i++) {
      series.add((double) x[i], y[i]);
    }
    return series;
  }

  private static boolean hasFiniteValue(XYSeries series) {
    for (int i = 0; i < series.getItemCount(); i++) {
      Number value = series.getY(i);
      if (value != null && Double.isFinite(value.doubleValue())) {
        return true;
      }
    }
    return false;
  }

  private static String formatBucket(long millis) {
    if (millis % 3_600_000L == 0) {
      return (millis / 3_600_000L) + " h";
    }
    if (millis % 60_000L == 0) {
      return (millis / 60_000L) + " min";
    }
    if (millis % 1000L == 0) {
      return (millis / 1000L) + " s";
    }
    if (millis >= 1000L) {
      return Math.round(millis / 1000.0) + " s";
    }
    return millis + " ms";
  }

  private static String formatDuration(long millis) {
    if (millis >= 3_600_000L) {
      return formatUnit(millis, 3_600_000L, "h");
    }
    if (millis >= 60_000L) {
      return formatUnit(millis, 60_000L, "min");
    }
    return formatUnit(millis, 1000L, "s");
  }

  private static String formatUnit(long millis, long base, String unit) {
    if (millis % base == 0) {
      return (millis / base) + " " + unit;
    }
    return String.format(Locale.ROOT, "%.1f %s", millis / (double) base, unit);
  }

  private static void applyTheme(JFreeChart chart) {
    Color background = Objects.requireNonNullElse(UIManager.getColor("Panel.background"), Color.WHITE);
    Color foreground = Objects.requireNonNullElse(UIManager.getColor("Label.foreground"), Color.DARK_GRAY);
    Color grid = new Color(foreground.getRed(), foreground.getGreen(), foreground.getBlue(), 48);

    chart.setBackgroundPaint(background);
    if (chart.getLegend() != null) {
      chart.getLegend().setBackgroundPaint(background);
      chart.getLegend().setItemPaint(foreground);
    }

    CombinedDomainXYPlot combined = (CombinedDomainXYPlot) chart.getPlot();
    combined.setBackgroundPaint(background);
    styleAxis(combined.getDomainAxis(), foreground);

    for (XYPlot plot : combined.getSubplots()) {
      plot.setBackgroundPaint(background);
      plot.setOutlinePaint(grid);
      plot.setDomainGridlinePaint(grid);
      plot.setRangeGridlinePaint(grid);
      styleAxis(plot.getRangeAxis(), foreground);
    }
  }

  private static void styleAxis(Axis axis, Color foreground) {
    axis.setLabelPaint(foreground);
    axis.setTickLabelPaint(foreground);
    axis.setAxisLinePaint(foreground);
    axis.setTickMarkPaint(foreground);
  }
}
