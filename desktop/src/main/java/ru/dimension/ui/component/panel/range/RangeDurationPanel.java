package ru.dimension.ui.component.panel.range;

import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_DAYS;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_DAYS_BACKGROUND;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_HOURS;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_HOURS_BACKGROUND;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_MINUTES;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_MINUTES_BACKGROUND;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.Date;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import ru.dimension.ui.laf.LaF;

public class RangeDurationPanel extends JPanel {
  private final DurationBadge daysBadge;
  private final DurationBadge hoursBadge;
  private final DurationBadge minutesBadge;

  private long days;
  private int hours;
  private int minutes;

  public RangeDurationPanel() {
    setLayout(new GridLayout(1, 3, 10, 0));
    setOpaque(false);

    this.daysBadge = new DurationBadge(
        "Days",
        LaF.getBackgroundColor(RANGE_DURATION_DAYS, LaF.getLafType()),
        LaF.getBackgroundColor(RANGE_DURATION_DAYS_BACKGROUND, LaF.getLafType()));
    this.hoursBadge = new DurationBadge(
        "Hours",
        LaF.getBackgroundColor(RANGE_DURATION_HOURS, LaF.getLafType()),
        LaF.getBackgroundColor(RANGE_DURATION_HOURS_BACKGROUND, LaF.getLafType()));
    this.minutesBadge = new DurationBadge(
        "Minutes",
        LaF.getBackgroundColor(RANGE_DURATION_MINUTES, LaF.getLafType()),
        LaF.getBackgroundColor(RANGE_DURATION_MINUTES_BACKGROUND, LaF.getLafType()));

    add(daysBadge);
    add(hoursBadge);
    add(minutesBadge);
    setRange(null, null);
  }

  public void setRange(Date from, Date to) {
    long durationMillis = from == null || to == null
        ? 0L
        : Math.max(0L, to.getTime() - from.getTime());
    long totalMinutes = Math.round(durationMillis / 60_000.0);

    this.days = totalMinutes / (24L * 60L);
    this.hours = (int) ((totalMinutes % (24L * 60L)) / 60L);
    this.minutes = (int) (totalMinutes % 60L);

    daysBadge.setValue(String.format("%02d", days));
    hoursBadge.setValue(String.format("%02d", hours));
    minutesBadge.setValue(String.format("%02d", minutes));
  }

  public long getDays() {
    return days;
  }

  public int getHours() {
    return hours;
  }

  public int getMinutes() {
    return minutes;
  }

  public String getDaysText() {
    return daysBadge.getValue();
  }

  public String getHoursText() {
    return hoursBadge.getValue();
  }

  public String getMinutesText() {
    return minutesBadge.getValue();
  }

  private static class DurationBadge extends JPanel {
    private final JLabel valueLabel;
    private final Color accentColor;
    private final Color backgroundColor;

    private DurationBadge(String title, Color accentColor, Color backgroundColor) {
      this.accentColor = accentColor;
      this.backgroundColor = backgroundColor;

      setLayout(new BorderLayout(0, 1));
      setOpaque(false);
      setPreferredSize(new Dimension(106, 72));
      setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

      this.valueLabel = new JLabel("00", SwingConstants.CENTER);
      this.valueLabel.setFont(valueLabel.getFont().deriveFont(Font.BOLD, 24f));
      this.valueLabel.setForeground(accentColor);

      JLabel titleLabel = new JLabel(title, SwingConstants.CENTER);
      titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 12f));
      titleLabel.setForeground(accentColor);

      add(valueLabel, BorderLayout.CENTER);
      add(titleLabel, BorderLayout.SOUTH);
    }

    private void setValue(String value) {
      valueLabel.setText(value);
    }

    private String getValue() {
      return valueLabel.getText();
    }

    @Override
    protected void paintComponent(Graphics g) {
      super.paintComponent(g);
      Graphics2D graphics = (Graphics2D) g.create();
      graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      graphics.setColor(backgroundColor);
      graphics.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
      graphics.setColor(accentColor);
      graphics.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
      graphics.dispose();
    }
  }
}
