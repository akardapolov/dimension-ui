package ru.dimension.ui.view.panel.config.ui;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.event.ActionListener;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.border.EtchedBorder;
import org.jdesktop.swingx.JXTitledSeparator;
import ru.dimension.ui.component.broker.MessageBroker.Component;
import ru.dimension.ui.model.config.ModelNavigationMode;

public class NavigationSettingsPanel extends JPanel {

  private static final Component[] MODEL_TABS = {
      Component.WORKSPACE, Component.DASHBOARD, Component.PLAYGROUND
  };

  private final Map<Component, JRadioButton> treeButtons = new EnumMap<>(Component.class);
  private final Map<Component, JRadioButton> tablesButtons = new EnumMap<>(Component.class);

  public NavigationSettingsPanel() {
    setBorder(new EtchedBorder());
    setLayout(new BorderLayout());

    JPanel content = new JPanel();
    content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
    content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
    content.setOpaque(false);

    JXTitledSeparator separator = new JXTitledSeparator("Model navigation");
    separator.setAlignmentX(LEFT_ALIGNMENT);
    content.add(separator);

    for (Component tab : MODEL_TABS) {
      content.add(Box.createVerticalStrut(8));
      content.add(buildTabRow(tab));
    }

    content.add(Box.createVerticalStrut(10));

    JLabel hint = new JLabel("Restart the application to apply changes.");
    hint.setAlignmentX(LEFT_ALIGNMENT);
    content.add(hint);

    add(content, BorderLayout.NORTH);
  }

  private JPanel buildTabRow(Component tab) {
    JRadioButton rbTree = new JRadioButton("Tree with breadcrumb (collapsible)");
    JRadioButton rbTables = new JRadioButton("Classic: Profile / Task / Query tables");

    ButtonGroup group = new ButtonGroup();
    group.add(rbTree);
    group.add(rbTables);
    rbTree.setSelected(true);

    treeButtons.put(tab, rbTree);
    tablesButtons.put(tab, rbTables);

    JLabel tabLabel = new JLabel(tab.name());
    tabLabel.setFont(tabLabel.getFont().deriveFont(Font.BOLD));
    tabLabel.setAlignmentX(LEFT_ALIGNMENT);
    rbTree.setAlignmentX(LEFT_ALIGNMENT);
    rbTables.setAlignmentX(LEFT_ALIGNMENT);

    JPanel row = new JPanel();
    row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
    row.setOpaque(false);
    row.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));
    row.add(tabLabel);
    row.add(rbTree);
    row.add(rbTables);
    row.setAlignmentX(LEFT_ALIGNMENT);
    return row;
  }

  public ModelNavigationMode getSelectedMode(Component tab) {
    JRadioButton rbTables = tablesButtons.get(tab);
    return rbTables != null && rbTables.isSelected() ? ModelNavigationMode.TABLES : ModelNavigationMode.TREE;
  }

  public void setSelectedMode(Component tab, ModelNavigationMode mode) {
    if (mode == ModelNavigationMode.TABLES) {
      JRadioButton rbTables = tablesButtons.get(tab);
      if (rbTables != null) {
        rbTables.setSelected(true);
      }
    } else {
      JRadioButton rbTree = treeButtons.get(tab);
      if (rbTree != null) {
        rbTree.setSelected(true);
      }
    }
  }

  public void addChangeListener(ActionListener listener) {
    for (Component tab : MODEL_TABS) {
      JRadioButton rbTree = treeButtons.get(tab);
      JRadioButton rbTables = tablesButtons.get(tab);
      if (rbTree != null) {
        rbTree.addActionListener(listener);
      }
      if (rbTables != null) {
        rbTables.addActionListener(listener);
      }
    }
  }
}
