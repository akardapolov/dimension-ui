package ru.dimension.ui.view.icon;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import javax.swing.UIManager;

public class FilterActiveIcon extends AbstractPaintedIcon {

  public FilterActiveIcon() {
    this(14);
  }

  public FilterActiveIcon(int size) {
    super(size, size);
  }

  @Override
  public void paintIcon(Component c, Graphics g, int x, int y) {
    Graphics2D g2d = prepareGraphics(g);
    g2d.translate(x, y);

    float w = width;
    float h = height;
    Path2D funnel = new Path2D.Float();
    funnel.moveTo(w * 0.12f, h * 0.15f);
    funnel.lineTo(w * 0.88f, h * 0.15f);
    funnel.lineTo(w * 0.60f, h * 0.55f);
    funnel.lineTo(w * 0.60f, h * 0.88f);
    funnel.lineTo(w * 0.40f, h * 0.75f);
    funnel.lineTo(w * 0.40f, h * 0.55f);
    funnel.closePath();

    Color color = resolveColor(c);
    g2d.setColor(color);
    g2d.fill(funnel);
    g2d.setColor(brighter(color, 0.2f));
    g2d.draw(funnel);
    g2d.dispose();
  }

  private Color resolveColor(Component component) {
    Color color = UIManager.getColor("Component.accentColor");
    if (color == null && component != null) {
      color = component.getForeground();
    }
    if (color == null) {
      color = UIManager.getColor("Label.foreground");
    }
    return color != null ? color : Color.DARK_GRAY;
  }
}
