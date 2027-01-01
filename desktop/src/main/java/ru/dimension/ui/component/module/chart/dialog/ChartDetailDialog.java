package ru.dimension.ui.component.module.chart.dialog;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JRootPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.SwingConstants;
import ru.dimension.ui.component.module.chart.ChartModule;

public class ChartDetailDialog extends JDialog {

  private static final int PADDING = 20;
  private static final int MIN_WIDTH = 400;
  private static final int MIN_HEIGHT = 300;

  private final ChartModule chartModule;

  public ChartDetailDialog(ChartModule chartModule) {
    this.chartModule = chartModule;
    initializeDialog();
    installEscToClose();
  }

  private void initializeDialog() {
    setTitle("Chart details");
    setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    setModal(true);
    setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));
    setLayout(new BorderLayout());
    add(createTitleHeader(), BorderLayout.NORTH);
    add(chartModule.getTabbedPane(), BorderLayout.CENTER);

    pack();
    clampToScreen();
    setLocationRelativeTo(null);

    addWindowListener(new WindowAdapter() {
      @Override
      public void windowOpened(WindowEvent e) {
        SwingUtilities.invokeLater(() -> chartModule.applyDividersOnce(false));
      }
    });
  }

  private JComponent createTitleHeader() {
    JPanel panel = new JPanel(new BorderLayout(8, 0));
    panel.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
    panel.setBackground(headerBackground());
    panel.setOpaque(true);

    String moduleTitle = chartModule.getTitle();

    JLabel prefix = new JLabel("");
    prefix.setFont(prefix.getFont().deriveFont(java.awt.Font.BOLD));
    prefix.setForeground(headerForeground());
    panel.add(prefix, BorderLayout.WEST);

    if (moduleTitle != null && !moduleTitle.isBlank()) {
      JLabel titleLabel = new JLabel(moduleTitle, SwingConstants.LEFT);
      titleLabel.setToolTipText(chartModule.getToolTipText());
      titleLabel.setForeground(headerForeground());
      panel.add(titleLabel, BorderLayout.CENTER);
    }

    return panel;
  }

  private Color baseBackground() {
    Color bg = UIManager.getColor("Panel.background");
    return bg != null ? bg : getBackground();
  }

  private Color headerBackground() {
    Color bg = baseBackground();
    return isDark(bg) ? mix(bg, Color.WHITE, 0.08f) : mix(bg, Color.BLACK, 0.08f);
  }

  private Color headerForeground() {
    return isDark(baseBackground()) ? new Color(235, 240, 245) : new Color(55, 60, 66);
  }

  private static boolean isDark(Color color) {
    double luminance = 0.299 * color.getRed() + 0.587 * color.getGreen() + 0.114 * color.getBlue();
    return luminance < 140;
  }

  private static Color mix(Color a, Color b, float ratio) {
    float r = Math.max(0f, Math.min(1f, ratio));
    return new Color(
        (int) (a.getRed()   * (1 - r) + b.getRed()   * r),
        (int) (a.getGreen() * (1 - r) + b.getGreen() * r),
        (int) (a.getBlue()  * (1 - r) + b.getBlue()  * r));
  }

  public void sizeRelativeTo(Component parent) {
    Window anchor = parent instanceof Window w
        ? w
        : (parent == null ? null : SwingUtilities.getWindowAncestor(parent));
    if (anchor == null || !anchor.isShowing()) {
      anchor = null;
    }

    if (anchor != null) {
      int width = anchor.getWidth() - PADDING * 2;
      int height = anchor.getHeight() - PADDING;
      setSize(Math.max(width, MIN_WIDTH), Math.max(height, MIN_HEIGHT));
      clampToScreen();
      setLocationRelativeTo(anchor);
    } else {
      Rectangle usable = usableScreenBounds();
      setSize(Math.max(usable.width - PADDING * 2, MIN_WIDTH),
              Math.max(usable.height - PADDING, MIN_HEIGHT));
      setLocationRelativeTo(null);
    }
  }

  private void clampToScreen() {
    Rectangle usable = usableScreenBounds();
    setSize(Math.min(getWidth(), usable.width), Math.min(getHeight(), usable.height));
  }

  private Rectangle usableScreenBounds() {
    GraphicsConfiguration gc = getGraphicsConfiguration();
    if (gc == null) {
      gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
          .getDefaultScreenDevice().getDefaultConfiguration();
    }
    Rectangle bounds = gc.getBounds();
    Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(gc);
    return new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
                         bounds.width - insets.left - insets.right,
                         bounds.height - insets.top - insets.bottom);
  }

  private void installEscToClose() {
    final String actionKey = "CHART_DETAIL_DIALOG_CLOSE_ON_ESC";
    JRootPane root = getRootPane();

    root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
        .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), actionKey);

    root.getActionMap().put(actionKey, new AbstractAction() {
      @Override
      public void actionPerformed(ActionEvent e) {
        ChartDetailDialog.this.dispatchEvent(
            new WindowEvent(ChartDetailDialog.this, WindowEvent.WINDOW_CLOSING)
        );
      }
    });
  }

  public ChartModule getChartModule() {
    return chartModule;
  }
}
