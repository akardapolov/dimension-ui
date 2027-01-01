package ru.dimension.ui.component.panel.range;

import static ru.dimension.ui.laf.LafColorGroup.BORDER;
import static ru.dimension.ui.laf.LafColorGroup.CHART_PANEL;
import static ru.dimension.ui.laf.LafColorGroup.LABEL_FONT_COLOR;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_NOT_SELECTED_FONT_COLOR;
import static ru.dimension.ui.laf.LafColorGroup.RANGE_SELECTED_FONT_COLOR;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.beans.PropertyChangeListener;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import lombok.Data;
import lombok.extern.log4j.Log4j2;
import org.painlessgridbag.PainlessGridBag;
import ru.dimension.ui.component.panel.popup.base.ConfigPopupPanel;
import ru.dimension.ui.helper.DateHelper;
import ru.dimension.ui.helper.PGHelper;
import ru.dimension.ui.laf.LaF;
import ru.dimension.ui.model.view.RangeHistory;
import ru.dimension.ui.view.panel.DateTimeEditor;
import ru.dimension.ui.view.panel.DateTimePicker;

@Data
@Log4j2
public class HistoryRangePanel extends JPanel {
  private final JRadioButton day;
  private final JRadioButton week;
  private final JRadioButton month;
  private final JRadioButton custom;
  private final ButtonGroup buttonGroup;
  private final ConfigPopupPanel configPopupPanel;
  private final DateTimePicker dateTimePickerFrom;
  private final DateTimePicker dateTimePickerTo;
  private final RangeDurationPanel rangeDurationPanel;
  private final JButton buttonApplyRange;
  private javax.swing.Timer borderTimer;
  private Border originalFromBorder, originalToBorder;

  private BiConsumer<String, RangeHistory> runAction;

  private Date lastValidFrom;
  private Date lastValidTo;

  public HistoryRangePanel() {
    this(null);
  }

  public HistoryRangePanel(JLabel label) {
    this.day = new JRadioButton(RangeHistory.DAY.getName(), true);
    this.week = new JRadioButton(RangeHistory.WEEK.getName(), false);
    this.month = new JRadioButton(RangeHistory.MONTH.getName(), false);
    this.custom = new JRadioButton(RangeHistory.CUSTOM.getName(), false);

    SimpleDateFormat format = new SimpleDateFormat("dd-MM-yyyy HH:mm");

    this.dateTimePickerFrom = new DateTimePicker();
    this.dateTimePickerFrom.setFormats(format);

    this.dateTimePickerTo = new DateTimePicker();
    this.dateTimePickerTo.setFormats(format);

    Map.Entry<Date, Date> range = DateHelper.getRangeDate();
    dateTimePickerFrom.setDate(range.getKey());
    dateTimePickerTo.setDate(range.getValue());

    lastValidFrom = range.getKey();
    lastValidTo = range.getValue();

    this.rangeDurationPanel = new RangeDurationPanel();
    this.rangeDurationPanel.setRange(range.getKey(), range.getValue());
    this.rangeDurationPanel.setToolTipText("Selected range duration");

    originalFromBorder = dateTimePickerFrom.getEditor().getBorder();
    originalToBorder   = dateTimePickerTo.getEditor().getBorder();

    this.configPopupPanel = new ConfigPopupPanel(this::createPopupContent, "Custom range", "Close");
    this.configPopupPanel.getButton().setToolTipText("Open custom date and time range");

    this.buttonApplyRange = new JButton("Apply");
    this.buttonApplyRange.addActionListener(e ->
        SwingUtilities.invokeLater(() -> configPopupPanel.closePopup()));

    this.buttonGroup = new ButtonGroup();
    buttonGroup.add(day);
    buttonGroup.add(week);
    buttonGroup.add(month);
    buttonGroup.add(custom);

    LaF.setBackgroundConfigPanel(CHART_PANEL, this);

    PainlessGridBag gbl = new PainlessGridBag(this, PGHelper.getPGConfig(1), false);

    if (label != null) {
      gbl.row()
          .cell(label).cell(day).cell(week).cell(month).cell(custom).cell(configPopupPanel)
          .cellXRemainder(new JLabel()).fillX();

      PGHelper.setConstrainsInsets(gbl, label, 0, 10);
    } else {
      gbl.row()
          .cell(day).cell(week).cell(month).cell(custom).cell(configPopupPanel)
          .cellXRemainder(new JLabel()).fillX();
    }

    PGHelper.setConstrainsInsets(gbl, day, 0);
    PGHelper.setConstrainsInsets(gbl, week, 0);
    PGHelper.setConstrainsInsets(gbl, month, 0);
    PGHelper.setConstrainsInsets(gbl, custom, 0);
    PGHelper.setConstrainsInsets(gbl, configPopupPanel, 0);

    gbl.done();

    colorButton(RangeHistory.DAY);

    day.addActionListener(e -> {
      if (runAction != null) runAction.accept("rangeChanged", RangeHistory.DAY);
      colorButton(RangeHistory.DAY);
    });
    week.addActionListener(e -> {
      if (runAction != null) runAction.accept("rangeChanged", RangeHistory.WEEK);
      colorButton(RangeHistory.WEEK);
    });
    month.addActionListener(e -> {
      if (runAction != null) runAction.accept("rangeChanged", RangeHistory.MONTH);
      colorButton(RangeHistory.MONTH);
    });
    custom.addActionListener(e -> {
      if (runAction != null) runAction.accept("rangeChanged", RangeHistory.CUSTOM);
      colorButton(RangeHistory.CUSTOM);
      configPopupPanel.openPopup();
    });

    setupDateChangeListeners();
  }

  private JPanel createPopupContent() {
    JPanel popupPanel = new JPanel(new BorderLayout(0, 8));
    popupPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

    JPanel rangePanel = new JPanel(new GridLayout(1, 2, 16, 0));
    rangePanel.setOpaque(false);
    rangePanel.add(createDateTimeSection("From", dateTimePickerFrom));
    rangePanel.add(createDateTimeSection("To", dateTimePickerTo));
    popupPanel.add(rangePanel, BorderLayout.CENTER);

    JPanel footerPanel = new JPanel(new BorderLayout(0, 8));
    footerPanel.setOpaque(false);

    JPanel durationPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
    durationPanel.setOpaque(false);
    durationPanel.add(rangeDurationPanel);
    footerPanel.add(durationPanel, BorderLayout.NORTH);

    JPanel actionPanel = new JPanel(new BorderLayout());
    actionPanel.setOpaque(false);
    actionPanel.add(buttonApplyRange, BorderLayout.EAST);
    footerPanel.add(actionPanel, BorderLayout.CENTER);
    popupPanel.add(footerPanel, BorderLayout.SOUTH);
    return popupPanel;
  }

  private JPanel createDateTimeSection(String title, DateTimePicker picker) {
    JPanel section = new JPanel(new BorderLayout(0, 4));
    section.setOpaque(false);

    TitledBorder titledBorder = BorderFactory.createTitledBorder(
        BorderFactory.createLineBorder(LaF.getColorBorder(BORDER), 1),
        title,
        TitledBorder.LEFT,
        TitledBorder.TOP,
        getFont().deriveFont(Font.BOLD),
        LaF.getBackgroundColor(LABEL_FONT_COLOR, LaF.getLafType()));
    section.setBorder(BorderFactory.createCompoundBorder(
        titledBorder,
        BorderFactory.createEmptyBorder(2, 8, 8, 8)));

    JPanel editorPanel = new JPanel(new BorderLayout());
    editorPanel.setOpaque(false);
    editorPanel.add(picker.getEditor(), BorderLayout.CENTER);
    section.add(editorPanel, BorderLayout.CENTER);
    return section;
  }

  public void colorButton(RangeHistory selectedRange) {
    Color colorSelected = LaF.getBackgroundColor(RANGE_SELECTED_FONT_COLOR, LaF.getLafType());
    Color colorNotSelected = LaF.getBackgroundColor(RANGE_NOT_SELECTED_FONT_COLOR, LaF.getLafType());

    day.setForeground(selectedRange == RangeHistory.DAY ? colorSelected : colorNotSelected);
    week.setForeground(selectedRange == RangeHistory.WEEK ? colorSelected : colorNotSelected);
    month.setForeground(selectedRange == RangeHistory.MONTH ? colorSelected : colorNotSelected);
    custom.setForeground(selectedRange == RangeHistory.CUSTOM ? colorSelected : colorNotSelected);
  }

  public void setSelectedRange(RangeHistory range) {
    switch (range) {
      case DAY -> day.setSelected(true);
      case WEEK -> week.setSelected(true);
      case MONTH -> month.setSelected(true);
      case CUSTOM -> custom.setSelected(true);
    }
    colorButton(range);
  }

  private void setupDateChangeListeners() {
    PropertyChangeListener dateChangeListener = evt -> {
      if (!"date".equals(evt.getPropertyName())) {
        return;
      }

      boolean fromChanged = evt.getSource() == dateTimePickerFrom;
      Date newDate = (Date) evt.getNewValue();

      Date candidateFrom = fromChanged ? newDate : dateTimePickerFrom.getDate();
      Date candidateTo = fromChanged ? dateTimePickerTo.getDate() : newDate;

      if (candidateTo.before(candidateFrom)) {
        if (fromChanged) {
          dateTimePickerFrom.setDate(lastValidFrom);
        } else {
          dateTimePickerTo.setDate(lastValidTo);
        }

        log.warn("Start date must be before the end date");
        highlightWrongPicker(fromChanged);
        return;
      }

      lastValidFrom = candidateFrom;
      lastValidTo = candidateTo;
      rangeDurationPanel.setRange(candidateFrom, candidateTo);
    };

    dateTimePickerFrom.addPropertyChangeListener(dateChangeListener);
    dateTimePickerTo.addPropertyChangeListener(dateChangeListener);
  }

  private void highlightWrongPicker(boolean fromWrong) {
    final DateTimeEditor target = fromWrong ? dateTimePickerFrom.getEditor() : dateTimePickerTo.getEditor();
    target.setBorder(BorderFactory.createLineBorder(Color.RED, 2));
    buttonApplyRange.setEnabled(false);

    if (borderTimer != null) borderTimer.stop();
    borderTimer = new javax.swing.Timer(3_000, e -> {
      target.setBorder(fromWrong ? originalFromBorder : originalToBorder);
      buttonApplyRange.setEnabled(true);
      borderTimer.stop();
    });
    borderTimer.setRepeats(false);
    borderTimer.start();
  }
}
