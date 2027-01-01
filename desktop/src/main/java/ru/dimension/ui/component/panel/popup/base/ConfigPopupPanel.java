package ru.dimension.ui.component.panel.popup.base;

import static ru.dimension.ui.laf.LafColorGroup.CHART_PANEL;

import com.github.lgooddatepicker.zinternaltools.InternalUtilities;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.MouseInfo;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Instant;
import java.util.function.Supplier;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import ru.dimension.ui.component.panel.popup.internal.CustomPopup;
import ru.dimension.ui.component.panel.popup.internal.CustomPopup.CustomPopupCloseListener;
import ru.dimension.ui.laf.LaF;

public class ConfigPopupPanel extends JPanel implements CustomPopupCloseListener {
  private CustomPopup popup = null;
  private JPanel contentPanel;
  private Instant lastPopupCloseTime = Instant.now();
  private final JButton button;
  private Supplier<JPanel> contentSupplier;

  private Supplier<JPanel> controlSupplier;

  private final String buttonTextClosed;
  private final String buttonTextOpen;

  private float popupOpacity = 1.0f;

  public ConfigPopupPanel() {
    this(() -> {
      JPanel panel = new JPanel();
      panel.add(new JLabel("Module is under development"));
      panel.setPreferredSize(new Dimension(200, 200));
      return panel;
    }, " << ", " >> ");
  }

  public ConfigPopupPanel(Supplier<JPanel> contentSupplier) {
    this(contentSupplier, " << ", " >> ");
  }

  public JButton getButton() {
    return button;
  }

  public ConfigPopupPanel(Supplier<JPanel> contentSupplier,
                          String buttonTextClosed,
                          String buttonTextOpen) {
    this.contentSupplier = contentSupplier;
    this.buttonTextClosed = buttonTextClosed;
    this.buttonTextOpen = buttonTextOpen;
    this.button = new JButton(buttonTextClosed);
    button.setMargin(new Insets(0, 5, 0, 5));

    LaF.setBackgroundConfigPanel(CHART_PANEL, this);

    setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
    add(button);

    button.addMouseListener(new MouseAdapter() {
      @Override
      public void mousePressed(MouseEvent e) {
        togglePopup();
      }
    });
  }

  public void updateContent(Supplier<JPanel> newSupplier) {
    this.contentSupplier = newSupplier;
  }

  public void updateControlPanel(Supplier<JPanel> controlSupplier) {
    this.controlSupplier = controlSupplier;
  }

  public void setPopupOpacity(float opacity) {
    this.popupOpacity = Math.max(0.1f, Math.min(1.0f, opacity));
    if (popup != null) {
      popup.setOpacity(this.popupOpacity);
    }
  }

  public float getPopupOpacity() {
    return popupOpacity;
  }

  private void togglePopup() {
    if ((Instant.now().toEpochMilli() - lastPopupCloseTime.toEpochMilli()) < 200) {
      return;
    }
    openPopup();
  }

  public void openPopup() {
    if (isPopupOpen()) {
      closePopup();
      return;
    }
    if (!isEnabled()) {
      return;
    }

    contentPanel = contentSupplier.get();
    contentPanel.addMouseListener(new MouseAdapter() {
      @Override
      public void mouseExited(MouseEvent e) {
        if ((e.getModifiersEx() & InputEvent.BUTTON1_DOWN_MASK) != 0) {
          return;
        }
        if (!isMouseInPopupArea() && !isMouseInButtonArea()) {
          closePopup();
        }
      }
    });

    JPanel controlPanel = (controlSupplier != null) ? controlSupplier.get() : null;

    Window owner = SwingUtilities.getWindowAncestor(this);

    if (controlPanel != null) {
      popup = new CustomPopup(contentPanel, controlPanel, owner, this);
    } else {
      popup = new CustomPopup(contentPanel, owner, this);
    }

    popup.setOpacity(popupOpacity);

    int defaultX = button.getLocationOnScreen().x;
    int defaultY = button.getLocationOnScreen().y + button.getHeight() + 2;

    zSetPopupLocation(popup, defaultX, defaultY, this, button, 2, 6);
    popup.show();
    button.setText(buttonTextOpen);
  }

  private boolean isMouseInPopupArea() {
    if (popup == null || contentPanel == null) return false;
    Rectangle popupBounds = popup.getBounds();
    popupBounds.setLocation(popup.getLocationOnScreen());
    return popupBounds.contains(MouseInfo.getPointerInfo().getLocation());
  }

  private boolean isMouseInButtonArea() {
    Rectangle buttonBounds = button.getBounds();
    buttonBounds.setLocation(button.getLocationOnScreen());
    return buttonBounds.contains(MouseInfo.getPointerInfo().getLocation());
  }

  private void zSetPopupLocation(CustomPopup popup,
                                 int defaultX,
                                 int defaultY,
                                 JComponent picker,
                                 JComponent verticalFlipReference,
                                 int verticalFlipDistance,
                                 int bottomOverlapAllowed) {
    Window topWindowOrNull = SwingUtilities.getWindowAncestor(picker);
    Rectangle workingArea = InternalUtilities.getScreenWorkingArea(topWindowOrNull);
    int popupWidth = popup.getBounds().width;
    int popupHeight = popup.getBounds().height;
    Rectangle popupRectangle = new Rectangle(defaultX, defaultY, popupWidth, popupHeight);

    if (popupRectangle.getMaxY() > (workingArea.getMaxY() + bottomOverlapAllowed)) {
      popupRectangle.y = verticalFlipReference.getLocationOnScreen().y
          - popupHeight - verticalFlipDistance;
    }
    if (popupRectangle.getMaxX() > workingArea.getMaxX()) {
      popupRectangle.x -= (popupRectangle.getMaxX() - workingArea.getMaxX());
    }
    if (popupRectangle.getMaxY() > (workingArea.getMaxY() + bottomOverlapAllowed)) {
      popupRectangle.y -= (popupRectangle.getMaxY() - workingArea.getMaxY());
    }
    if (popupRectangle.x < workingArea.x) {
      popupRectangle.x += (workingArea.x - popupRectangle.x);
    }
    if (popupRectangle.y < workingArea.y) {
      popupRectangle.y += (workingArea.y - popupRectangle.y);
    }
    popup.setLocation(popupRectangle.x, popupRectangle.y);
  }

  public boolean isPopupOpen() {
    return popup != null;
  }

  public void closePopup() {
    if (popup != null) {
      popup.hide();
    }
  }

  @Override
  public void zEventCustomPopupWasClosed(CustomPopup popup) {
    this.popup = null;
    contentPanel = null;
    lastPopupCloseTime = Instant.now();
    button.setText(buttonTextClosed);
  }
}
