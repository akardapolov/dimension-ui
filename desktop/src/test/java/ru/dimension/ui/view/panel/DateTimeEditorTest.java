package ru.dimension.ui.view.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import ru.dimension.ui.component.panel.range.HistoryRangePanel;

public class DateTimeEditorTest {
  @Test
  public void setDateUpdatesSummaryAndSliders() throws Exception {
    onEdt(() -> {
      DateTimeEditor editor = new DateTimeEditor();
      editor.setFormats(new SimpleDateFormat("dd-MM-yyyy HH:mm"));
      Date date = date(2026, Calendar.DECEMBER, 29, 16, 45, 12);

      editor.setDate(date);

      assertEquals(date, editor.getDate());
      assertEquals("29-12-2026 16:45", editor.getFormattedDate());
      assertEquals(16, editor.getHourSlider().getValue());
      assertEquals(45, editor.getMinuteSlider().getValue());
      assertEquals(DateTimeEditor.Mode.DATE, editor.getMode());
    });
  }

  @Test
  public void selectingDayPreservesTime() throws Exception {
    onEdt(() -> {
      DateTimeEditor editor = new DateTimeEditor();
      editor.setDate(date(2026, Calendar.DECEMBER, 29, 16, 45, 12));

      editor.getMonthView().setSelectionDate(date(2027, Calendar.JANUARY, 5, 0, 0, 0));
      Date updated = editor.getDate();
      Calendar calendar = Calendar.getInstance();
      calendar.setTime(updated);

      assertEquals(2027, calendar.get(Calendar.YEAR));
      assertEquals(Calendar.JANUARY, calendar.get(Calendar.MONTH));
      assertEquals(5, calendar.get(Calendar.DAY_OF_MONTH));
      assertEquals(16, calendar.get(Calendar.HOUR_OF_DAY));
      assertEquals(45, calendar.get(Calendar.MINUTE));
      assertEquals(12, calendar.get(Calendar.SECOND));
    });
  }

  @Test
  public void slidersUpdateTimeAndResetSeconds() throws Exception {
    onEdt(() -> {
      DateTimeEditor editor = new DateTimeEditor();
      List<String> events = new ArrayList<>();
      editor.addPropertyChangeListener("date", evt -> events.add(evt.getPropertyName()));
      editor.setDate(date(2026, Calendar.DECEMBER, 29, 10, 20, 30));
      events.clear();

      editor.showTimeMode();
      editor.getHourSlider().setValue(23);
      editor.getMinuteSlider().setValue(59);
      Date updated = editor.getDate();
      Calendar calendar = Calendar.getInstance();
      calendar.setTime(updated);

      assertEquals(DateTimeEditor.Mode.TIME, editor.getMode());
      assertEquals(2026, calendar.get(Calendar.YEAR));
      assertEquals(Calendar.DECEMBER, calendar.get(Calendar.MONTH));
      assertEquals(29, calendar.get(Calendar.DAY_OF_MONTH));
      assertEquals(23, calendar.get(Calendar.HOUR_OF_DAY));
      assertEquals(59, calendar.get(Calendar.MINUTE));
      assertEquals(0, calendar.get(Calendar.SECOND));
      assertEquals(0, calendar.get(Calendar.MILLISECOND));
      assertFalse(events.isEmpty());

      editor.showDateMode();
      assertEquals(DateTimeEditor.Mode.DATE, editor.getMode());
      assertEquals(updated, editor.getDate());
    });
  }

  @Test
  public void pickerDelegatesDateAndUpdatesButtonText() throws Exception {
    onEdt(() -> {
      DateTimePicker picker = new DateTimePicker();
      picker.setFormats(new SimpleDateFormat("dd-MM-yyyy HH:mm"));
      List<String> events = new ArrayList<>();
      picker.addPropertyChangeListener("date", evt -> events.add(evt.getPropertyName()));
      Date date = date(2026, Calendar.DECEMBER, 29, 8, 15, 0);

      picker.setDate(date);

      assertEquals(date, picker.getDate());
      assertEquals("29-12-2026 08:15", picker.getButton().getText());
      assertFalse(events.isEmpty());

      picker.getEditor().showTimeMode();
      picker.getEditor().getHourSlider().setValue(9);
      assertEquals(9, picker.getDate().toInstant()
          .atZone(java.time.ZoneId.systemDefault())
          .getHour());
      assertEquals(picker.getEditor().getFormattedDate(), picker.getButton().getText());
    });
  }

  @Test
  public void pickerEditorCanBeEmbeddedInAnotherPanel() throws Exception {
    onEdt(() -> {
      DateTimePicker picker = new DateTimePicker();
      JPanel host = new JPanel();

      host.add(picker.getEditor());

      assertEquals(host, picker.getEditor().getParent());
    });
  }

  @Test
  public void historyRangePanelRejectsInvalidPickerOrder() throws Exception {
    onEdt(() -> {
      HistoryRangePanel panel = new HistoryRangePanel();
      Date validFrom = date(2026, Calendar.JANUARY, 1, 10, 0, 0);
      Date validTo = date(2026, Calendar.JANUARY, 2, 10, 0, 0);
      panel.getDateTimePickerFrom().setDate(validFrom);
      panel.getDateTimePickerTo().setDate(validTo);

      panel.getDateTimePickerFrom().setDate(date(2026, Calendar.JANUARY, 3, 10, 0, 0));

      assertEquals(validFrom, panel.getDateTimePickerFrom().getDate());
      assertEquals(validTo, panel.getDateTimePickerTo().getDate());
    });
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
