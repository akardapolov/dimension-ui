package ru.dimension.ui.helper;

import java.awt.Color;
import java.awt.event.MouseEvent;
import javax.swing.JButton;
import javax.swing.Timer;
import javax.swing.ToolTipManager;
import ru.dimension.ui.prompt.Internationalization;

public final class DetailsButtonHint {

  private static final int HIGHLIGHT_DELAY_MS = 4000;
  private static final Color HIGHLIGHT_COLOR = new Color(255, 200, 0);
  private static final String HINT_KEY = "chartDetailsHint";

  private DetailsButtonHint() {
  }

  public static void show(JButton button) {
    if (button == null) {
      return;
    }

    String hint = Internationalization.getInternationalizationBundle().getString(HINT_KEY);

    button.setToolTipText(hint);
    button.setBackground(HIGHLIGHT_COLOR);
    button.setOpaque(true);
    button.setContentAreaFilled(true);

    ToolTipManager.sharedInstance().mouseMoved(new MouseEvent(
        button,
        MouseEvent.MOUSE_MOVED,
        System.currentTimeMillis(),
        0,
        Math.max(1, button.getWidth() / 2),
        Math.max(1, button.getHeight() / 2),
        0,
        false));

    Timer timer = new Timer(HIGHLIGHT_DELAY_MS, null);
    timer.addActionListener(e -> {
      button.setBackground(null);
      button.setOpaque(false);
      timer.stop();
    });
    timer.setRepeats(false);
    timer.start();
  }
}
