package ru.dimension.ui.component.panel.range;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_DAYS;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_DAYS_BACKGROUND;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_HOURS;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_HOURS_BACKGROUND;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_MINUTES;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_DURATION_MINUTES_BACKGROUND;

import java.awt.Color;
import java.util.Calendar;
import java.util.Date;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import ru.dimension.ui.laf.LaF;
import ru.dimension.ui.laf.LaFType;

public class RangeDurationPanelTest {
  @Test
  public void setRangeSplitsDurationIntoDaysHoursAndMinutes() throws Exception {
    onEdt(() -> {
      RangeDurationPanel panel = new RangeDurationPanel();

      panel.setRange(
          date(2026, Calendar.DECEMBER, 1, 10, 15, 0),
          date(2026, Calendar.DECEMBER, 3, 12, 45, 0));

      assertEquals(2, panel.getDays());
      assertEquals(2, panel.getHours());
      assertEquals(30, panel.getMinutes());
      assertEquals("02", panel.getDaysText());
      assertEquals("02", panel.getHoursText());
      assertEquals("30", panel.getMinutesText());
    });
  }

  @Test
  public void setRangeRoundsSecondsToNearestMinute() throws Exception {
    onEdt(() -> {
      RangeDurationPanel panel = new RangeDurationPanel();

      panel.setRange(
          date(2026, Calendar.DECEMBER, 29, 0, 0, 0),
          date(2026, Calendar.DECEMBER, 29, 23, 59, 59));

      assertEquals(1, panel.getDays());
      assertEquals(0, panel.getHours());
      assertEquals(0, panel.getMinutes());
    });
  }

  @Test
  public void setRangeClampsNegativeDurationToZero() throws Exception {
    onEdt(() -> {
      RangeDurationPanel panel = new RangeDurationPanel();

      panel.setRange(
          date(2026, Calendar.DECEMBER, 3, 12, 45, 0),
          date(2026, Calendar.DECEMBER, 1, 10, 15, 0));

      assertEquals(0, panel.getDays());
      assertEquals(0, panel.getHours());
      assertEquals(0, panel.getMinutes());
      assertEquals("00", panel.getDaysText());
      assertEquals("00", panel.getHoursText());
      assertEquals("00", panel.getMinutesText());
    });
  }

  @Test
  public void historyRangePanelUpdatesDurationWhenPickersChange() throws Exception {
    onEdt(() -> {
      HistoryRangePanel panel = new HistoryRangePanel();

      panel.getDateTimePickerFrom().setDate(date(2020, Calendar.JANUARY, 1, 10, 0, 0));
      panel.getDateTimePickerTo().setDate(date(2020, Calendar.JANUARY, 3, 12, 30, 0));

      assertEquals(2, panel.getRangeDurationPanel().getDays());
      assertEquals(2, panel.getRangeDurationPanel().getHours());
      assertEquals(30, panel.getRangeDurationPanel().getMinutes());

      panel.getDateTimePickerTo().setDate(date(2020, Calendar.JANUARY, 3, 13, 45, 0));

      assertEquals(2, panel.getRangeDurationPanel().getDays());
      assertEquals(3, panel.getRangeDurationPanel().getHours());
      assertEquals(45, panel.getRangeDurationPanel().getMinutes());
    });
  }

  @Test
  public void durationColorsAreDistinctAndThemeSpecific() {
    for (LaFType type : LaFType.values()) {
      Color days = LaF.getBackgroundColor(RANGE_DURATION_DAYS, type);
      Color hours = LaF.getBackgroundColor(RANGE_DURATION_HOURS, type);
      Color minutes = LaF.getBackgroundColor(RANGE_DURATION_MINUTES, type);
      Color daysBackground = LaF.getBackgroundColor(RANGE_DURATION_DAYS_BACKGROUND, type);
      Color hoursBackground = LaF.getBackgroundColor(RANGE_DURATION_HOURS_BACKGROUND, type);
      Color minutesBackground = LaF.getBackgroundColor(RANGE_DURATION_MINUTES_BACKGROUND, type);

      assertNotNull(days);
      assertNotNull(hours);
      assertNotNull(minutes);
      assertNotNull(daysBackground);
      assertNotNull(hoursBackground);
      assertNotNull(minutesBackground);
      assertNotEquals(days, hours);
      assertNotEquals(hours, minutes);
      assertNotEquals(days, minutes);
      assertNotEquals(daysBackground, hoursBackground);
      assertNotEquals(hoursBackground, minutesBackground);
      assertNotEquals(daysBackground, minutesBackground);
    }

    assertNotEquals(
        LaF.getBackgroundColor(RANGE_DURATION_DAYS, LaFType.LIGHT),
        LaF.getBackgroundColor(RANGE_DURATION_DAYS, LaFType.DARK));
    assertNotEquals(
        LaF.getBackgroundColor(RANGE_DURATION_HOURS, LaFType.LIGHT),
        LaF.getBackgroundColor(RANGE_DURATION_HOURS, LaFType.DARK));
    assertNotEquals(
        LaF.getBackgroundColor(RANGE_DURATION_MINUTES, LaFType.LIGHT),
        LaF.getBackgroundColor(RANGE_DURATION_MINUTES, LaFType.DARK));
  }

  private void onEdt(Runnable action) throws Exception {
    SwingUtilities.invokeAndWait(action);
  }

  private Date date(int year, int month, int day, int hour, int minute, int second) {
    Calendar calendar = Calendar.getInstance();
    calendar.clear();
    calendar.set(year, month, day, hour, minute, second);
    return calendar.getTime();
  }
}
