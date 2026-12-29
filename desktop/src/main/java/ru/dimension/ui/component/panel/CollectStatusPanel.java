package ru.dimension.ui.component.panel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.ToolTipManager;
import ru.dimension.ui.helper.ChartSettingsHelper;
import ru.dimension.ui.prompt.Internationalization;
import ru.dimension.ui.state.CollectHealthTracker;
import ru.dimension.ui.state.CollectState;
import ru.dimension.ui.state.CollectStatus;

public class CollectStatusPanel extends JPanel {

  private static final Color OK_COLOR = new Color(0x30, 0xA4, 0x6C);
  private static final Color SLOW_COLOR = new Color(0xFF, 0xB2, 0x24);
  private static final Color STALLED_COLOR = new Color(0xF7, 0x6B, 0x15);
  private static final Color ERROR_COLOR = new Color(0xE5, 0x48, 0x4D);

  private static final int BLINK_INTERVAL_MS = 600;
  private static final int TOOLTIP_DISMISS_DELAY_MS = 60_000;
  private static final int HORIZONTAL_PADDING = 24;

  private final JLabel dotLabel = new JLabel("\u25CF");
  private final JLabel statusLabel = new JLabel();
  private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss");

  private CollectStatus status;
  private boolean blinkOn = true;

  public CollectStatusPanel() {
    super(new BorderLayout(4, 0));
    setOpaque(false);

    CollectHealthTracker.getInstance().setRecoveryTicks(
        ChartSettingsHelper.loadChartUISettings().getCollectStatusRecoveryTicks());

    dotLabel.setOpaque(false);
    statusLabel.setOpaque(false);

    add(dotLabel, BorderLayout.WEST);
    add(statusLabel, BorderLayout.CENTER);

    KeepTooltipMouseListener tooltipListener = new KeepTooltipMouseListener();
    dotLabel.addMouseListener(tooltipListener);
    statusLabel.addMouseListener(tooltipListener);

    addComponentListener(new ComponentAdapter() {
      @Override
      public void componentResized(ComponentEvent e) {
        refresh();
      }
    });

    Timer blinkTimer = new Timer(BLINK_INTERVAL_MS, e -> {
      blinkOn = !blinkOn;
      refresh();
    });
    blinkTimer.start();
  }

  public void updateStatus(CollectStatus newStatus) {
    this.status = newStatus;
    refresh();
  }

  private void refresh() {
    if (status == null) {
      dotLabel.setVisible(false);
      statusLabel.setVisible(false);
      dotLabel.setToolTipText(null);
      statusLabel.setToolTipText(null);
      return;
    }

    String tooltip = buildTooltip(status);
    dotLabel.setToolTipText(tooltip);
    statusLabel.setToolTipText(tooltip);
    dotLabel.setVisible(true);
    statusLabel.setVisible(true);

    Color color = colorOf(status.state());
    dotLabel.setForeground(CollectState.OK.equals(status.state()) && !blinkOn
        ? dim(color)
        : color);

    String longText = longText(status);
    String shortText = shortText(status);
    statusLabel.setText(fits(longText) ? longText : shortText);
  }

  private String longText(CollectStatus status) {
    if (CollectState.OK.equals(status.state())) {
      if (status.periodMs() > 0 && status.lastTickTs() > 0) {
        long remainingMs = status.periodMs() - (System.currentTimeMillis() - status.lastTickTs());
        long seconds = clamp(remainingMs, 0, status.periodMs()) / 1000;
        return format("collectStatusCountdown", seconds);
      }
      return shortText(status);
    }
    return status.message();
  }

  private String shortText(CollectStatus status) {
    return switch (status.state()) {
      case OK -> bundleString("collectStatusShortOk");
      case SLOW -> bundleString("collectStatusShortSlow");
      case STALLED -> bundleString("collectStatusShortStalled");
      case ERROR -> bundleString("collectStatusShortError");
    };
  }

  private boolean fits(String text) {
    int width = getWidth();
    if (width <= 0) {
      return true;
    }
    FontMetrics metrics = statusLabel.getFontMetrics(statusLabel.getFont());
    return metrics.stringWidth(text) + dotLabel.getPreferredSize().width + HORIZONTAL_PADDING <= width;
  }

  private Color colorOf(CollectState state) {
    return switch (state) {
      case SLOW -> SLOW_COLOR;
      case STALLED -> STALLED_COLOR;
      case ERROR -> ERROR_COLOR;
      case OK -> OK_COLOR;
    };
  }

  private static Color dim(Color color) {
    return new Color(color.getRed(), color.getGreen(), color.getBlue(), 120);
  }

  private static long clamp(long value,
                            long min,
                            long max) {
    return Math.max(min, Math.min(max, value));
  }

  private static String format(String key,
                               Object... args) {
    return MessageFormat.format(bundleString(key), args);
  }

  private static String bundleString(String key) {
    return Internationalization.getInternationalizationBundle().getString(key);
  }

  private String buildTooltip(CollectStatus status) {
    String lastPointLabel = bundleString("collectStatusTooltipLastPoint");
    String lagLabel = bundleString("collectStatusTooltipLag");
    String typicalLabel = bundleString("collectStatusTooltipTypical");

    StringBuilder tooltip = new StringBuilder("<html>");
    if (status.lastDataTs() > 0) {
      tooltip.append(lastPointLabel).append(": ")
          .append(timeFormat.format(new Date(status.lastDataTs())))
          .append("<br>");
    }
    if (status.lagMs() > 0) {
      tooltip.append(lagLabel).append(": ")
          .append(Math.round(status.lagMs() / 1000.0)).append(" s<br>");
    }
    if (status.typicalIntervalMs() > 0) {
      tooltip.append(typicalLabel).append(": ")
          .append(Math.round(status.typicalIntervalMs() / 1000.0)).append(" s<br>");
    }
    if (!CollectState.OK.equals(status.state()) && !status.message().isEmpty()) {
      tooltip.append(status.message()).append("<br>");
    }
    tooltip.append("</html>");
    return tooltip.toString();
  }

  private static final class KeepTooltipMouseListener extends MouseAdapter {

    private int previousDismissDelay = -1;

    @Override
    public void mouseEntered(MouseEvent e) {
      ToolTipManager toolTipManager = ToolTipManager.sharedInstance();
      previousDismissDelay = toolTipManager.getDismissDelay();
      toolTipManager.setDismissDelay(TOOLTIP_DISMISS_DELAY_MS);
    }

    @Override
    public void mouseExited(MouseEvent e) {
      if (previousDismissDelay > 0) {
        ToolTipManager.sharedInstance().setDismissDelay(previousDismissDelay);
        previousDismissDelay = -1;
      }
    }
  }
}
