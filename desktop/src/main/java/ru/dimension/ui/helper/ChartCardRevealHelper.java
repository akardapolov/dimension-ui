package ru.dimension.ui.helper;

import java.awt.Component;
import java.awt.Point;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.jdesktop.swingx.JXTaskPane;

public final class ChartCardRevealHelper {

  private ChartCardRevealHelper() {
  }

  public static void revealCentered(JXTaskPane card, JViewport viewport) {
    SwingUtilities.invokeLater(() -> {
      if (card.isCollapsed()) {
        card.setCollapsed(false);
      }
      scrollToTop(card, viewport);
    });
  }

  public static void revealVisible(JXTaskPane card, JViewport viewport) {
    SwingUtilities.invokeLater(() -> {
      if (card.isCollapsed()) {
        card.setCollapsed(false);
      }
      card.scrollRectToVisible(card.getBounds());
    });
  }

  private static void scrollToTop(Component component, JViewport viewport) {
    if (!component.isShowing()) {
      return;
    }

    Component view = viewport.getView();

    Point componentPos = SwingUtilities.convertPoint(
        component.getParent(),
        component.getLocation(),
        view
    );

    int topMargin = 10;

    int maxScrollY = Math.max(0, view.getPreferredSize().height - viewport.getHeight());

    int targetY = Math.max(0, Math.min(componentPos.y - topMargin, maxScrollY));

    int startY = viewport.getViewPosition().y;
    int distance = targetY - startY;

    if (Math.abs(distance) < 5) {
      viewport.setViewPosition(new Point(0, targetY));
      return;
    }

    final int DURATION = 500;
    final int DELAY = 15;
    final long startTime = System.currentTimeMillis();

    Timer timer = new Timer(DELAY, null);
    timer.addActionListener(e -> {
      long now = System.currentTimeMillis();
      long elapsed = now - startTime;
      float progress = (float) elapsed / DURATION;

      if (progress >= 1.0f) {
        viewport.setViewPosition(new Point(0, targetY));
        timer.stop();
      } else {
        double ease = 0.5 * (1 - Math.cos(progress * Math.PI));
        int newY = (int) (startY + (distance * ease));

        newY = Math.max(0, Math.min(newY, maxScrollY));

        viewport.setViewPosition(new Point(0, newY));
      }
    });
    timer.start();
  }
}
