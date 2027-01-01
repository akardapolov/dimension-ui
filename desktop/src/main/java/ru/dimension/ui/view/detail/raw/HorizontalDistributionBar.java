package ru.dimension.ui.view.detail.raw;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.ToolTipManager;
import javax.swing.UIManager;

public class HorizontalDistributionBar extends JComponent {

  public record Segment(String key, double amount, Color color) {
  }

  private record Cell(Segment segment, int x, int width, String label, List<Segment> grouped) {
  }

  private static final int BAR_HEIGHT = 22;
  private static final int INSET = 3;
  private static final int GAP = 1;
  private static final int LABEL_PADDING = 6;
  private static final int FILL_ALPHA = 90;
  private static final int HOVER_ALPHA = 160;
  private static final int TOOLTIP_ITEMS = 10;
  private static final int TOOLTIP_KEY_LENGTH = 100;

  private final List<Segment> segments = new ArrayList<>();
  private final double total;

  private List<Cell> cells = List.of();
  private int layoutWidth = -1;
  private int hoveredIndex = -1;

  public HorizontalDistributionBar(List<Segment> input) {
    if (input != null) {
      input.stream()
          .filter(s -> s.amount() > 0)
          .sorted(Comparator.comparingDouble(Segment::amount).reversed())
          .forEach(segments::add);
    }
    total = segments.stream().mapToDouble(Segment::amount).sum();

    setOpaque(false);
    ToolTipManager.sharedInstance().registerComponent(this);

    MouseAdapter mouseHandler = new MouseAdapter() {
      @Override
      public void mouseMoved(MouseEvent e) {
        setHovered(cellIndexAt(e.getX()));
      }

      @Override
      public void mouseExited(MouseEvent e) {
        setHovered(-1);
      }
    };
    addMouseListener(mouseHandler);
    addMouseMotionListener(mouseHandler);
  }

  @Override
  public Dimension getPreferredSize() {
    return new Dimension(100, BAR_HEIGHT);
  }

  @Override
  public Dimension getMinimumSize() {
    return new Dimension(20, BAR_HEIGHT);
  }

  @Override
  public Dimension getMaximumSize() {
    return new Dimension(Integer.MAX_VALUE, BAR_HEIGHT);
  }

  @Override
  public String getToolTipText(MouseEvent event) {
    int index = cellIndexAt(event.getX());
    if (index < 0) {
      return null;
    }

    Cell cell = cells.get(index);
    StringBuilder html = new StringBuilder("<html><b>")
        .append(escape(cell.segment().key()))
        .append("</b><br/>")
        .append(exactPercent(cell.segment().amount()));

    if (!cell.grouped().isEmpty()) {
      html.append("<hr/>");
      cell.grouped().stream()
          .limit(TOOLTIP_ITEMS)
          .forEach(s -> html.append(escape(s.key()))
              .append(": ")
              .append(exactPercent(s.amount()))
              .append("<br/>"));
      if (cell.grouped().size() > TOOLTIP_ITEMS) {
        html.append("...");
      }
    }
    return html.append("</html>").toString();
  }

  @Override
  protected void paintComponent(Graphics g) {
    updateLayout();

    Graphics2D g2 = (Graphics2D) g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

    int w = getWidth();
    int h = getHeight();

    g2.setColor(uiColor("Component.borderColor", new Color(190, 190, 190)));
    g2.drawRect(0, 0, w - 1, h - 1);

    g2.setFont(labelFont());
    FontMetrics fm = g2.getFontMetrics();
    Color textColor = uiColor("Label.foreground", Color.BLACK);

    int barHeight = h - 2 * INSET;
    int textY = INSET + (barHeight + fm.getAscent() - fm.getDescent()) / 2;

    for (int i = 0; i < cells.size(); i++) {
      Cell cell = cells.get(i);
      if (cell.width() <= 0) {
        continue;
      }

      Color color = cell.segment().color() != null ? cell.segment().color() : Color.GRAY;

      g2.setColor(withAlpha(color, i == hoveredIndex ? HOVER_ALPHA : FILL_ALPHA));
      g2.fillRect(cell.x(), INSET, cell.width(), barHeight);

      g2.setColor(color);
      g2.drawRect(cell.x(), INSET, cell.width() - 1, barHeight - 1);

      int labelWidth = fm.stringWidth(cell.label());
      if (labelWidth <= cell.width()) {
        g2.setColor(textColor);
        g2.drawString(cell.label(), cell.x() + (cell.width() - labelWidth) / 2, textY);
      }
    }

    g2.dispose();
  }

  private void updateLayout() {
    int width = getWidth();
    if (width == layoutWidth) {
      return;
    }
    layoutWidth = width;
    hoveredIndex = -1;

    int inner = width - 2 * INSET;
    if (segments.isEmpty() || total <= 0 || inner <= 0) {
      cells = List.of();
      return;
    }

    FontMetrics fm = getFontMetrics(labelFont());

    int visible = segments.size();
    List<Segment> grouped = List.of();
    List<Segment> shown = segments;

    if (requiredWidth(segments, fm) > inner) {
      for (visible = Math.max(segments.size() - 2, 1); visible >= 1; visible--) {
        grouped = segments.subList(visible, segments.size());
        shown = new ArrayList<>(segments.subList(0, visible));
        shown.add(others(grouped));
        if (visible == 1 || requiredWidth(shown, fm) <= inner) {
          break;
        }
      }
    }

    int[] widths = distributeWidths(shown, fm, inner - GAP * (shown.size() - 1));

    List<Cell> result = new ArrayList<>(shown.size());
    int x = INSET;
    for (int i = 0; i < shown.size(); i++) {
      Segment segment = shown.get(i);
      boolean isOthers = !grouped.isEmpty() && i == shown.size() - 1;
      result.add(new Cell(segment, x, widths[i], label(segment.amount()),
                          isOthers ? grouped : List.of()));
      x += widths[i] + GAP;
    }
    cells = result;
  }

  private Segment others(List<Segment> grouped) {
    double amount = grouped.stream().mapToDouble(Segment::amount).sum();
    return new Segment("Others (" + grouped.size() + ")", amount, Color.GRAY);
  }

  private int minWidth(Segment segment, FontMetrics fm) {
    return fm.stringWidth(label(segment.amount())) + LABEL_PADDING;
  }

  private int requiredWidth(List<Segment> items, FontMetrics fm) {
    int sum = GAP * (items.size() - 1);
    for (Segment segment : items) {
      sum += minWidth(segment, fm);
      if (sum > getWidth()) {
        break;
      }
    }
    return sum;
  }

  private int[] distributeWidths(List<Segment> items, FontMetrics fm, int available) {
    int n = items.size();
    double[] widths = new double[n];
    boolean[] fixed = new boolean[n];

    boolean changed = true;
    while (changed) {
      changed = false;

      double freeWidth = available;
      double freeAmount = 0;
      for (int i = 0; i < n; i++) {
        if (fixed[i]) {
          freeWidth -= widths[i];
        } else {
          freeAmount += items.get(i).amount();
        }
      }

      for (int i = 0; i < n; i++) {
        if (!fixed[i]) {
          widths[i] = freeWidth * items.get(i).amount() / freeAmount;
        }
      }

      for (int i = 0; i < n; i++) {
        int min = minWidth(items.get(i), fm);
        if (!fixed[i] && widths[i] < min) {
          widths[i] = min;
          fixed[i] = true;
          changed = true;
        }
      }
    }

    double sum = 0;
    for (double value : widths) {
      sum += value;
    }
    double scale = sum > available ? Math.max(available, 0) / sum : 1.0;

    int[] result = new int[n];
    double cumulative = 0;
    int previous = 0;
    for (int i = 0; i < n; i++) {
      cumulative += widths[i] * scale;
      int next = (int) Math.round(cumulative);
      result[i] = next - previous;
      previous = next;
    }
    return result;
  }

  private int cellIndexAt(int x) {
    updateLayout();
    for (int i = 0; i < cells.size(); i++) {
      Cell cell = cells.get(i);
      if (x >= cell.x() && x < cell.x() + cell.width()) {
        return i;
      }
    }
    return -1;
  }

  private void setHovered(int index) {
    if (index != hoveredIndex) {
      hoveredIndex = index;
      repaint();
    }
  }

  private String label(double amount) {
    double percent = amount / total * 100.0;
    long value = percent < 10
        ? (long) Math.ceil(percent - 1e-9)
        : Math.round(percent);

    if (value >= 100 && amount < total) {
      value = 99;
    }
    return Math.max(value, 1) + "%";
  }

  private String exactPercent(double amount) {
    double percent = amount / total * 100.0;
    return percent < 0.01 ? "&lt;0.01%" : String.format("%.2f%%", percent);
  }

  private static String escape(String text) {
    String value = text.length() > TOOLTIP_KEY_LENGTH
        ? text.substring(0, TOOLTIP_KEY_LENGTH) + "..."
        : text;
    return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }

  private static Font labelFont() {
    Font font = UIManager.getFont("Label.font");
    if (font == null) {
      font = new Font(Font.SANS_SERIF, Font.PLAIN, 11);
    }
    return font.deriveFont(Font.BOLD, 10f);
  }

  private static Color uiColor(String key, Color fallback) {
    Color color = UIManager.getColor(key);
    return color != null ? color : fallback;
  }

  private static Color withAlpha(Color color, int alpha) {
    return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
  }
}
