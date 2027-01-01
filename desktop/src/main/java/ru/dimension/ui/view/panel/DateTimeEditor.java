package ru.dimension.ui.view.panel;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Hashtable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import org.jdesktop.swingx.JXMonthView;
import org.jdesktop.swingx.calendar.SingleDaySelectionModel;
import ru.dimension.ui.helper.DateHelper;

public class DateTimeEditor extends JPanel {
  public enum Mode {
    DATE,
    TIME
  }

  private static final String DATE_CARD = "date";
  private static final String TIME_CARD = "time";

  private final JXMonthView monthView;
  private final JSlider hourSlider;
  private final JSlider minuteSlider;
  private final JLabel hourValue;
  private final JLabel minuteValue;
  private final JLabel summaryLabel;
  private final JToggleButton dateButton;
  private final JToggleButton timeButton;
  private final CardLayout contentLayout;
  private final JPanel contentPanel;

  private Date date;
  private DateFormat format;
  private Mode mode;
  private boolean updating;

  public DateTimeEditor() {
    this.date = new Date();
    this.format = new SimpleDateFormat(DateHelper.formatPattern);
    this.mode = Mode.DATE;

    setLayout(new BorderLayout(0, 6));
    setOpaque(false);

    this.dateButton = new JToggleButton("Date");
    this.timeButton = new JToggleButton("Time");
    this.dateButton.setFocusable(false);
    this.timeButton.setFocusable(false);
    this.dateButton.setToolTipText("Select day");
    this.timeButton.setToolTipText("Select hours and minutes");

    ButtonGroup modeGroup = new ButtonGroup();
    modeGroup.add(dateButton);
    modeGroup.add(timeButton);

    this.summaryLabel = new JLabel();
    this.summaryLabel.setFont(summaryLabel.getFont().deriveFont(Font.BOLD));
    this.summaryLabel.setHorizontalAlignment(SwingConstants.RIGHT);

    JPanel modePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    modePanel.setOpaque(false);
    modePanel.add(dateButton);
    modePanel.add(timeButton);

    JPanel headerPanel = new JPanel(new BorderLayout(8, 0));
    headerPanel.setOpaque(false);
    headerPanel.add(modePanel, BorderLayout.WEST);
    headerPanel.add(summaryLabel, BorderLayout.CENTER);
    add(headerPanel, BorderLayout.NORTH);

    this.monthView = new JXMonthView();
    this.monthView.setSelectionModel(new SingleDaySelectionModel());
    this.monthView.setZoomable(false);
    this.monthView.setPreferredSize(new Dimension(260, 190));
    this.monthView.getSelectionModel().addDateSelectionListener(evt -> {
      if (updating) {
        return;
      }
      Date selected = monthView.getSelectionDate();
      if (selected != null) {
        applyDatePart(selected);
      }
    });

    this.hourSlider = new JSlider(0, 23, 0);
    this.minuteSlider = new JSlider(0, 59, 0);
    configureSlider(hourSlider, 6);
    configureSlider(minuteSlider, 15);

    this.hourValue = new JLabel("00", SwingConstants.RIGHT);
    this.minuteValue = new JLabel("00", SwingConstants.RIGHT);
    this.hourValue.setFont(hourValue.getFont().deriveFont(Font.BOLD));
    this.minuteValue.setFont(minuteValue.getFont().deriveFont(Font.BOLD));

    this.contentLayout = new CardLayout();
    this.contentPanel = new JPanel(contentLayout);
    this.contentPanel.setOpaque(false);
    this.contentPanel.setPreferredSize(new Dimension(260, 190));

    JPanel datePanel = new JPanel(new BorderLayout());
    datePanel.setOpaque(false);
    datePanel.add(monthView, BorderLayout.CENTER);

    JPanel timePanel = new JPanel();
    timePanel.setLayout(new BoxLayout(timePanel, BoxLayout.Y_AXIS));
    timePanel.setOpaque(false);
    timePanel.setBorder(BorderFactory.createEmptyBorder(12, 4, 4, 4));
    timePanel.add(createSliderRow("Hours", hourSlider, hourValue));
    timePanel.add(Box.createVerticalStrut(14));
    timePanel.add(createSliderRow("Minutes", minuteSlider, minuteValue));
    timePanel.add(Box.createVerticalGlue());

    contentPanel.add(datePanel, DATE_CARD);
    contentPanel.add(timePanel, TIME_CARD);
    add(contentPanel, BorderLayout.CENTER);

    dateButton.addActionListener(e -> showMode(Mode.DATE));
    timeButton.addActionListener(e -> showMode(Mode.TIME));

    hourSlider.addChangeListener(e -> {
      if (!updating) {
        applyTimePart();
      }
    });
    minuteSlider.addChangeListener(e -> {
      if (!updating) {
        applyTimePart();
      }
    });

    showMode(Mode.DATE);
    updateControls();
  }

  private void configureSlider(JSlider slider, int majorTickSpacing) {
    slider.setOpaque(false);
    slider.setPaintTicks(true);
    slider.setPaintLabels(true);
    slider.setMajorTickSpacing(majorTickSpacing);
    slider.setMinorTickSpacing(1);
    slider.setSnapToTicks(false);

    Hashtable<Integer, JLabel> labels = new Hashtable<>();
    for (int value = 0; value < slider.getMaximum(); value += majorTickSpacing) {
      labels.put(value, new JLabel(String.valueOf(value)));
    }
    slider.setLabelTable(labels);
  }

  private JPanel createSliderRow(String title, JSlider slider, JLabel valueLabel) {
    JPanel row = new JPanel(new BorderLayout(8, 2));
    row.setOpaque(false);

    JLabel titleLabel = new JLabel(title);
    titleLabel.setPreferredSize(new Dimension(56, titleLabel.getPreferredSize().height));
    row.add(titleLabel, BorderLayout.WEST);
    row.add(slider, BorderLayout.CENTER);

    valueLabel.setPreferredSize(new Dimension(32, valueLabel.getPreferredSize().height));
    row.add(valueLabel, BorderLayout.EAST);
    return row;
  }

  public Mode getMode() {
    return mode;
  }

  public void showDateMode() {
    showMode(Mode.DATE);
  }

  public void showTimeMode() {
    showMode(Mode.TIME);
  }

  private void showMode(Mode newMode) {
    this.mode = newMode;
    contentLayout.show(contentPanel, newMode == Mode.DATE ? DATE_CARD : TIME_CARD);
    dateButton.setSelected(newMode == Mode.DATE);
    timeButton.setSelected(newMode == Mode.TIME);
  }

  public Date getDate() {
    return date == null ? null : new Date(date.getTime());
  }

  public void setDate(Date newDate) {
    if (newDate == null) {
      return;
    }
    if (date != null && date.getTime() == newDate.getTime()) {
      updateControls();
      return;
    }
    Date oldDate = date;
    this.date = new Date(newDate.getTime());
    updateControls();
    firePropertyChange("date", oldDate == null ? null : new Date(oldDate.getTime()), new Date(this.date.getTime()));
  }

  public void setFormats(DateFormat newFormat) {
    if (newFormat == null) {
      return;
    }
    this.format = newFormat;
    updateSummary();
  }

  public String getFormattedDate() {
    return date == null ? "" : format.format(date);
  }

  public JXMonthView getMonthView() {
    return monthView;
  }

  public JSlider getHourSlider() {
    return hourSlider;
  }

  public JSlider getMinuteSlider() {
    return minuteSlider;
  }

  @Override
  public void setEnabled(boolean enabled) {
    super.setEnabled(enabled);
    if (monthView != null) {
      monthView.setEnabled(enabled);
    }
    if (hourSlider != null) {
      hourSlider.setEnabled(enabled);
    }
    if (minuteSlider != null) {
      minuteSlider.setEnabled(enabled);
    }
    if (dateButton != null) {
      dateButton.setEnabled(enabled);
    }
    if (timeButton != null) {
      timeButton.setEnabled(enabled);
    }
  }

  private void applyDatePart(Date selectedDate) {
    Calendar selected = Calendar.getInstance();
    selected.setTime(selectedDate);

    Calendar result = Calendar.getInstance();
    result.setTime(date == null ? new Date() : date);
    result.set(Calendar.YEAR, selected.get(Calendar.YEAR));
    result.set(Calendar.MONTH, selected.get(Calendar.MONTH));
    result.set(Calendar.DAY_OF_MONTH, selected.get(Calendar.DAY_OF_MONTH));
    setDate(result.getTime());
  }

  private void applyTimePart() {
    Calendar result = Calendar.getInstance();
    result.setTime(date == null ? new Date() : date);
    result.set(Calendar.HOUR_OF_DAY, hourSlider.getValue());
    result.set(Calendar.MINUTE, minuteSlider.getValue());
    result.set(Calendar.SECOND, 0);
    result.set(Calendar.MILLISECOND, 0);
    setDate(result.getTime());
  }

  private void updateControls() {
    updating = true;
    try {
      updateSummary();
      if (date == null) {
        return;
      }

      Calendar calendar = Calendar.getInstance();
      calendar.setTime(date);

      int hour = calendar.get(Calendar.HOUR_OF_DAY);
      int minute = calendar.get(Calendar.MINUTE);
      hourSlider.setValue(hour);
      minuteSlider.setValue(minute);
      hourValue.setText(String.format("%02d", hour));
      minuteValue.setText(String.format("%02d", minute));

      Calendar dayCalendar = Calendar.getInstance();
      dayCalendar.setTime(date);
      dayCalendar.set(Calendar.HOUR_OF_DAY, 0);
      dayCalendar.set(Calendar.MINUTE, 0);
      dayCalendar.set(Calendar.SECOND, 0);
      dayCalendar.set(Calendar.MILLISECOND, 0);
      Date dayStart = dayCalendar.getTime();
      monthView.setSelectionDate(dayStart);
      monthView.ensureDateVisible(dayStart);
    } finally {
      updating = false;
    }
  }

  private void updateSummary() {
    summaryLabel.setText(getFormattedDate());
  }
}
