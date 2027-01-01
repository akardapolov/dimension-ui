package ru.dimension.ui.component.panel.popup.action;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import org.jdesktop.swingx.JXTitledSeparator;
import ru.dimension.ui.component.broker.MessageBroker;
import ru.dimension.ui.component.panel.popup.base.ConfigPopupPanel;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.state.AutoDetailConfig;
import ru.dimension.ui.state.BreakdownDisplayMode;
import ru.dimension.ui.state.ChartKey;
import ru.dimension.ui.state.RawDisplayMode;
import ru.dimension.ui.state.UIState;

public class ActionPanel extends ConfigPopupPanel {

  private static final int POPUP_WIDTH = 280;

  private final MessageBroker.Component component;
  private final JLabel autoActiveIndicator;

  private ChartKey chartKey;
  private TableInfo tableInfo;
  private Runnable changeListener;
  private AutoDetailConfig config;
  private boolean showAutoSection;

  public ActionPanel(MessageBroker.Component component) {
    super(ActionPanel::createStubContent, "Action >>", "Action <<");

    this.component = component;

    this.autoActiveIndicator = new JLabel("⟳");
    this.autoActiveIndicator.setVisible(false);
    this.autoActiveIndicator.setFocusable(false);
    this.autoActiveIndicator.setToolTipText("Auto mode is active");
    this.autoActiveIndicator.setAlignmentY(Component.CENTER_ALIGNMENT);
    this.autoActiveIndicator.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 0));

    add(autoActiveIndicator);
  }

  public void init(ChartKey chartKey,
                   TableInfo tableInfo,
                   Runnable changeListener,
                   boolean showAutoSection) {
    this.chartKey = chartKey;
    this.tableInfo = tableInfo;
    this.changeListener = changeListener;
    this.showAutoSection = showAutoSection;
    this.config = UIState.INSTANCE.getOrCreateAutoDetailConfig(chartKey);

    updateContent(this::createContent);
    updateAutoIndicator();
  }

  public boolean isAutoEnabled() {
    return config != null && config.isAnyEnabled();
  }

  private static JPanel createStubContent() {
    JPanel panel = new JPanel();
    panel.add(new JLabel("Module is under development"));
    panel.setPreferredSize(new Dimension(200, 200));
    return panel;
  }

  private JPanel createContent() {
    AutoDetailConfig localConfig = this.config;
    if (localConfig == null) {
      return createStubContent();
    }

    JPanel panel = new JPanel(new GridBagLayout());
    panel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

    GridBagConstraints gbc = new GridBagConstraints();
    gbc.gridx = 0;
    gbc.weightx = 1.0;
    gbc.anchor = GridBagConstraints.WEST;
    gbc.fill = GridBagConstraints.HORIZONTAL;

    int row = 0;

    if (showAutoSection) {
      gbc.gridy = row++;
      gbc.insets = new Insets(0, 0, 0, 0);
      panel.add(new JXTitledSeparator("Auto"), gbc);

      gbc.gridy = row++;
      gbc.insets = new Insets(2, 0, 0, 0);
      panel.add(createAutoCheckBox(localConfig), gbc);
    }

    gbc.gridy = row++;
    gbc.insets = new Insets(showAutoSection ? 8 : 0, 0, 0, 0);
    panel.add(new JXTitledSeparator("Raw"), gbc);

    gbc.gridy = row++;
    gbc.insets = new Insets(2, 0, 0, 0);
    panel.add(createRawModeContent(localConfig), gbc);

    gbc.gridy = row++;
    gbc.insets = new Insets(8, 0, 0, 0);
    panel.add(new JXTitledSeparator("Breakdown"), gbc);

    gbc.gridy = row++;
    gbc.insets = new Insets(2, 0, 0, 0);
    panel.add(createBreakdownModeContent(localConfig), gbc);

    Dimension preferred = panel.getPreferredSize();
    panel.setPreferredSize(new Dimension(POPUP_WIDTH, preferred.height));

    return panel;
  }

  private JCheckBox createAutoCheckBox(AutoDetailConfig localConfig) {
    JCheckBox detailAutoCheck = new JCheckBox("Auto update mode");
    detailAutoCheck.setToolTipText("The selected range is recomputed while new data arrives for it");
    detailAutoCheck.setSelected(localConfig.isDetailAuto());
    detailAutoCheck.addActionListener(e -> {
      localConfig.setDetailAuto(detailAutoCheck.isSelected());
      onChange();
    });
    return detailAutoCheck;
  }

  private JPanel createRawModeContent(AutoDetailConfig localConfig) {
    JPanel rawModePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    rawModePanel.setOpaque(false);

    JRadioButton tableButton = new JRadioButton("Table");
    tableButton.setOpaque(false);
    tableButton.setToolTipText("Show raw data as a searchable table (classic)");

    JRadioButton aggregatedButton = new JRadioButton("Aggregated");
    aggregatedButton.setOpaque(false);
    aggregatedButton.setToolTipText("Show raw data grouped by data collection batches");

    ButtonGroup group = new ButtonGroup();
    group.add(tableButton);
    group.add(aggregatedButton);

    RawDisplayMode current = localConfig.getRawDisplayMode();
    boolean aggregated = RawDisplayMode.AGGREGATED.equals(current);
    tableButton.setSelected(!aggregated);
    aggregatedButton.setSelected(aggregated);

    tableButton.addActionListener(e -> {
      if (tableButton.isSelected()) {
        localConfig.setRawDisplayMode(RawDisplayMode.TABLE);
        onChange();
      }
    });
    aggregatedButton.addActionListener(e -> {
      if (aggregatedButton.isSelected()) {
        localConfig.setRawDisplayMode(RawDisplayMode.AGGREGATED);
        onChange();
      }
    });

    rawModePanel.add(tableButton);
    rawModePanel.add(aggregatedButton);

    return rawModePanel;
  }

  private JPanel createBreakdownModeContent(AutoDetailConfig localConfig) {
    JPanel breakdownModePanel = new JPanel(new GridBagLayout());
    breakdownModePanel.setOpaque(false);

    GridBagConstraints gbc = new GridBagConstraints();
    gbc.gridx = 0;
    gbc.weightx = 1.0;
    gbc.anchor = GridBagConstraints.WEST;
    gbc.fill = GridBagConstraints.HORIZONTAL;

    JPanel modeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    modeRow.setOpaque(false);

    JRadioButton shortButton = new JRadioButton("Short");
    shortButton.setOpaque(false);
    shortButton.setToolTipText("Show breakdown charts only, arranged in a grid; click a chart to open detail");

    JRadioButton fullButton = new JRadioButton("Full");
    fullButton.setOpaque(false);
    fullButton.setToolTipText("Show breakdown charts with per-chart settings (classic)");

    ButtonGroup modeGroup = new ButtonGroup();
    modeGroup.add(shortButton);
    modeGroup.add(fullButton);

    BreakdownDisplayMode currentMode = localConfig.getBreakdownDisplayMode();
    boolean shortMode = BreakdownDisplayMode.SHORT.equals(currentMode);
    shortButton.setSelected(shortMode);
    fullButton.setSelected(!shortMode);

    JPanel columnsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    columnsRow.setOpaque(false);
    columnsRow.add(new JLabel("Columns:"));

    JRadioButton twoColumnsButton = new JRadioButton("2");
    JRadioButton threeColumnsButton = new JRadioButton("3");
    JRadioButton fiveColumnsButton = new JRadioButton("5");
    twoColumnsButton.setOpaque(false);
    threeColumnsButton.setOpaque(false);
    fiveColumnsButton.setOpaque(false);
    twoColumnsButton.setToolTipText("Show charts in 2 columns");
    threeColumnsButton.setToolTipText("Show charts in 3 columns");
    fiveColumnsButton.setToolTipText("Show charts in 5 columns");

    ButtonGroup columnsGroup = new ButtonGroup();
    columnsGroup.add(twoColumnsButton);
    columnsGroup.add(threeColumnsButton);
    columnsGroup.add(fiveColumnsButton);

    int currentColumns = localConfig.getBreakdownColumns();
    twoColumnsButton.setSelected(currentColumns == 2);
    threeColumnsButton.setSelected(currentColumns == 3 || currentColumns != 2 && currentColumns != 5);
    fiveColumnsButton.setSelected(currentColumns == 5);

    JRadioButton[] columnButtons = {twoColumnsButton, threeColumnsButton, fiveColumnsButton};
    int[] columnValues = {2, 3, 5};
    for (int i = 0; i < columnButtons.length; i++) {
      int value = columnValues[i];
      JRadioButton columnButton = columnButtons[i];
      columnButton.setEnabled(shortMode);
      columnButton.addActionListener(e -> {
        if (columnButton.isSelected()) {
          localConfig.setBreakdownColumns(value);
          onChange();
        }
      });
      columnsRow.add(columnButton);
    }

    shortButton.addActionListener(e -> {
      if (shortButton.isSelected()) {
        localConfig.setBreakdownDisplayMode(BreakdownDisplayMode.SHORT);
        for (JRadioButton button : columnButtons) {
          button.setEnabled(true);
        }
        onChange();
      }
    });
    fullButton.addActionListener(e -> {
      if (fullButton.isSelected()) {
        localConfig.setBreakdownDisplayMode(BreakdownDisplayMode.FULL);
        for (JRadioButton button : columnButtons) {
          button.setEnabled(false);
        }
        onChange();
      }
    });

    gbc.gridy = 0;
    breakdownModePanel.add(modeRow, gbc);
    gbc.gridy = 1;
    gbc.insets = new Insets(2, 0, 0, 0);
    breakdownModePanel.add(columnsRow, gbc);

    modeRow.add(shortButton);
    modeRow.add(fullButton);

    return breakdownModePanel;
  }

  private void onChange() {
    updateAutoIndicator();
    if (changeListener != null) {
      changeListener.run();
    }
  }

  private void updateAutoIndicator() {
    AutoDetailConfig localConfig = this.config;
    boolean active = localConfig != null && localConfig.isAnyEnabled();
    autoActiveIndicator.setVisible(active);
    autoActiveIndicator.setToolTipText(active ? "Auto mode is active" : null);
    revalidate();
    repaint();
  }
}
