package ru.dimension.ui.view.panel;

import java.awt.BorderLayout;
import java.awt.Insets;
import java.text.DateFormat;
import java.util.Date;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;

public class DateTimePicker extends JPanel {
  private final DateTimeEditor editor;
  private final JButton button;
  private final JPopupMenu popup;

  public DateTimePicker() {
    this(new Date());
  }

  public DateTimePicker(Date date) {
    this.editor = new DateTimeEditor();
    this.button = new JButton();
    this.popup = new JPopupMenu();

    setLayout(new BorderLayout());
    setOpaque(false);
    button.setMargin(new Insets(2, 8, 2, 8));
    add(button, BorderLayout.CENTER);

    popup.setLayout(new BorderLayout());
    popup.add(editor, BorderLayout.CENTER);

    editor.addPropertyChangeListener("date", evt -> {
      updateButtonText();
      firePropertyChange("date", evt.getOldValue(), evt.getNewValue());
    });
    button.addActionListener(e -> togglePopup());

    if (date != null) {
      editor.setDate(date);
    }
    updateButtonText();
  }

  private void togglePopup() {
    if (popup.isVisible()) {
      popup.setVisible(false);
      return;
    }
    if (editor.getParent() != popup) {
      popup.removeAll();
      popup.add(editor, BorderLayout.CENTER);
    }
    popup.pack();
    popup.show(button, 0, button.getHeight());
  }

  private void updateButtonText() {
    button.setText(editor.getFormattedDate());
  }

  public DateTimeEditor getEditor() {
    return editor;
  }

  public JButton getButton() {
    return button;
  }

  public void setDate(Date date) {
    editor.setDate(date);
  }

  public Date getDate() {
    return editor.getDate();
  }

  public void setFormats(DateFormat format) {
    editor.setFormats(format);
    updateButtonText();
  }

  @Override
  public void setEnabled(boolean enabled) {
    super.setEnabled(enabled);
    if (button != null) {
      button.setEnabled(enabled);
    }
    if (editor != null) {
      editor.setEnabled(enabled);
    }
  }
}
