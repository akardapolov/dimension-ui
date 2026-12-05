package ru.dimension.ui.view.panel.template;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.util.List;
import javax.swing.ButtonGroup;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.border.Border;
import org.apache.hc.core5.http.Method;
import org.jdesktop.swingx.JXTextField;
import org.jdesktop.swingx.JXTitledSeparator;
import org.painlessgridbag.PainlessGridBag;
import ru.dimension.ui.helper.FieldHighlighter;
import ru.dimension.ui.helper.GUIHelper;
import ru.dimension.ui.helper.PGHelper;
import ru.dimension.ui.model.config.Connection;
import ru.dimension.ui.model.parse.ParseType;
import ru.dimension.ui.model.type.ConnectionType;
import ru.dimension.ui.model.validation.TemplateDraft;
import ru.dimension.ui.model.validation.ValidationIssue;
import ru.dimension.ui.model.validation.ValidationSection;
import ru.dimension.ui.model.validation.ValidationSeverity;
import ru.dimension.ui.view.panel.config.connection.MethodRadioButtonPanel;
import ru.dimension.ui.view.panel.config.connection.ParseRadioButtonPanel;

public class ConnectionSectionPanel extends JPanel {

  private static final int TEXT_FIELD_COLUMNS = 20;

  private static final String PASSWORD_TOOLTIP =
      "Leave blank to keep the password from the template connection";

  private final JLabel typeBadge;
  private final ValidatedField connName;
  private final ValidatedField connUrl;

  private final CardLayout cardLayout;
  private final JPanel cardsPanel;

  private final JXTextField jdbcUser;
  private final JXTextField jdbcJar;
  private final JXTextField jdbcDriver;
  private final JPasswordField jdbcPassword;

  private final MethodRadioButtonPanel methodRadioButtonPanel;
  private final ParseRadioButtonPanel parseRadioButtonPanel;

  private final JXTextField jmxUser;
  private final JPasswordField jmxPassword;

  private final JRadioButton jmxRemote;
  private final JRadioButton jmxLocal;

  private final JXTextField osUser;
  private final JPasswordField osPassword;

  private final JRadioButton osRemote;
  private final JRadioButton osLocal;

  private ConnectionType currentType = ConnectionType.JDBC;

  public ConnectionSectionPanel() {
    setLayout(new BorderLayout(4, 4));

    this.typeBadge = new JLabel();
    this.connName = new ValidatedField("Connection name...");
    this.connName.setFieldKey("conn.name");
    this.connUrl = new ValidatedField("URL...");
    this.connUrl.setFieldKey("conn.url");

    JPanel commonPanel = new JPanel();
    PainlessGridBag gblCommon = new PainlessGridBag(commonPanel, PGHelper.getPGConfig(0), false);
    gblCommon.row().cell(new JLabel("Type")).cellXRemainder(typeBadge).fillX();
    gblCommon.row().cell(new JLabel("Name")).cellXRemainder(connName).fillX();
    gblCommon.row().cell(new JLabel("URL")).cellXRemainder(connUrl).fillX();
    gblCommon.done();

    Border border = GUIHelper.getGrayBorder();

    this.jdbcUser = new JXTextField();
    this.jdbcUser.setPrompt("Username...");
    this.jdbcUser.setColumns(TEXT_FIELD_COLUMNS);
    this.jdbcUser.setBorder(border);

    this.jdbcJar = new JXTextField();
    this.jdbcJar.setPrompt("Path to driver jar...");
    this.jdbcJar.setColumns(TEXT_FIELD_COLUMNS);
    this.jdbcJar.setBorder(border);

    this.jdbcDriver = new JXTextField();
    this.jdbcDriver.setPrompt("Driver class...");
    this.jdbcDriver.setColumns(TEXT_FIELD_COLUMNS);
    this.jdbcDriver.setBorder(border);

    this.jdbcPassword = new JPasswordField();
    this.jdbcPassword.setColumns(TEXT_FIELD_COLUMNS);
    this.jdbcPassword.setBorder(border);
    this.jdbcPassword.setToolTipText(PASSWORD_TOOLTIP);

    JPanel jdbcPanel = new JPanel();
    PainlessGridBag gblJdbc = new PainlessGridBag(jdbcPanel, PGHelper.getPGConfig(0), false);
    gblJdbc.row().cell(new JLabel("Username")).cellXRemainder(jdbcUser).fillX();
    gblJdbc.row().cell(new JLabel("Password")).cellXRemainder(jdbcPassword).fillX();
    gblJdbc.row().cell(new JLabel("Jar")).cellXRemainder(jdbcJar).fillX();
    gblJdbc.row().cell(new JLabel("Driver")).cellXRemainder(jdbcDriver).fillX();
    gblJdbc.row().cellXYRemainder(new JLabel()).fillXY();
    gblJdbc.done();

    this.methodRadioButtonPanel = new MethodRadioButtonPanel();
    this.methodRadioButtonPanel.setButtonView();
    this.parseRadioButtonPanel = new ParseRadioButtonPanel();
    this.parseRadioButtonPanel.setButtonView();

    JPanel httpPanel = new JPanel();
    PainlessGridBag gblHttp = new PainlessGridBag(httpPanel, PGHelper.getPGConfig(0), false);
    gblHttp.row().cell(new JLabel("Method"))
        .cell(methodRadioButtonPanel.getGetMethod())
        .cellXRemainder(new JLabel()).fillX();
    gblHttp.row().cell(new JLabel("Parse"))
        .cell(parseRadioButtonPanel.getParsePrometheus())
        .cell(parseRadioButtonPanel.getParseJson())
        .cellXRemainder(new JLabel()).fillX();
    gblHttp.row().cellXYRemainder(new JLabel()).fillXY();
    gblHttp.done();

    this.jmxUser = new JXTextField();
    this.jmxUser.setPrompt("Username...");
    this.jmxUser.setColumns(TEXT_FIELD_COLUMNS);
    this.jmxUser.setBorder(border);

    this.jmxPassword = new JPasswordField();
    this.jmxPassword.setColumns(TEXT_FIELD_COLUMNS);
    this.jmxPassword.setBorder(border);
    this.jmxPassword.setToolTipText(PASSWORD_TOOLTIP);

    this.jmxRemote = new JRadioButton("Remote (URL)", true);
    this.jmxLocal = new JRadioButton("Local JVM", false);

    ButtonGroup jmxModeGroup = new ButtonGroup();
    jmxModeGroup.add(jmxRemote);
    jmxModeGroup.add(jmxLocal);

    JPanel jmxPanel = new JPanel();
    PainlessGridBag gblJmx = new PainlessGridBag(jmxPanel, PGHelper.getPGConfig(0), false);
    gblJmx.row().cell(new JLabel("Mode")).cell(jmxRemote).cell(jmxLocal).cellXRemainder(new JLabel()).fillX();
    gblJmx.row().cell(new JLabel("Username")).cellXRemainder(jmxUser).fillX();
    gblJmx.row().cell(new JLabel("Password")).cellXRemainder(jmxPassword).fillX();
    gblJmx.row().cellXYRemainder(new JLabel()).fillXY();
    gblJmx.done();

    this.osUser = new JXTextField();
    this.osUser.setPrompt("Username...");
    this.osUser.setColumns(TEXT_FIELD_COLUMNS);
    this.osUser.setBorder(border);

    this.osPassword = new JPasswordField();
    this.osPassword.setColumns(TEXT_FIELD_COLUMNS);
    this.osPassword.setBorder(border);
    this.osPassword.setToolTipText(PASSWORD_TOOLTIP);

    this.osRemote = new JRadioButton("Remote (SSH)", true);
    this.osLocal = new JRadioButton("Local machine", false);

    ButtonGroup osModeGroup = new ButtonGroup();
    osModeGroup.add(osRemote);
    osModeGroup.add(osLocal);

    JPanel osPanel = new JPanel();
    PainlessGridBag gblOs = new PainlessGridBag(osPanel, PGHelper.getPGConfig(0), false);
    gblOs.row().cell(new JLabel("Mode")).cell(osRemote).cell(osLocal).cellXRemainder(new JLabel()).fillX();
    gblOs.row().cell(new JLabel("Username")).cellXRemainder(osUser).fillX();
    gblOs.row().cell(new JLabel("Password")).cellXRemainder(osPassword).fillX();
    gblOs.row().cellXYRemainder(new JLabel()).fillXY();
    gblOs.done();

    this.cardLayout = new CardLayout();
    this.cardsPanel = new JPanel(cardLayout);
    cardsPanel.add(jdbcPanel, ConnectionType.JDBC.name());
    cardsPanel.add(httpPanel, ConnectionType.HTTP.name());
    cardsPanel.add(jmxPanel, ConnectionType.JMX.name());
    cardsPanel.add(osPanel, ConnectionType.OS.name());

    add(new JXTitledSeparator("Connection"), BorderLayout.NORTH);

    JPanel center = new JPanel(new BorderLayout(4, 8));
    center.add(commonPanel, BorderLayout.NORTH);
    center.add(cardsPanel, BorderLayout.CENTER);
    add(center, BorderLayout.CENTER);
  }

  public void setOnChange(Runnable onChange) {
    connName.setOnChange(onChange);
    connUrl.setOnChange(onChange);
    addDocListener(jdbcUser, onChange);
    addDocListener(jdbcJar, onChange);
    addDocListener(jdbcDriver, onChange);
    addPasswordDocListener(jdbcPassword, onChange);
    addDocListener(jmxUser, onChange);
    addPasswordDocListener(jmxPassword, onChange);
    addDocListener(osUser, onChange);
    addPasswordDocListener(osPassword, onChange);

    ItemListener modeListener = e -> {
      if (e.getStateChange() == ItemEvent.SELECTED) {
        syncUrlEditable();
        onChange.run();
      }
    };
    jmxRemote.addItemListener(modeListener);
    jmxLocal.addItemListener(modeListener);
    osRemote.addItemListener(modeListener);
    osLocal.addItemListener(modeListener);
  }

  private void addDocListener(JXTextField field, Runnable onChange) {
    field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
      @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { onChange.run(); }
      @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { onChange.run(); }
      @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { onChange.run(); }
    });
  }

  private void addPasswordDocListener(JPasswordField field, Runnable onChange) {
    field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
      @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { onChange.run(); }
      @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { onChange.run(); }
      @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { onChange.run(); }
    });
  }

  public void loadFrom(TemplateDraft draft, Connection source) {
    this.currentType = draft.getConnectionType() == null ? ConnectionType.JDBC : draft.getConnectionType();
    typeBadge.setText("[ " + currentType.getName() + " ]");

    connName.setText(draft.getConnName());
    connUrl.setText(draft.getConnUrl());

    boolean jmxLocalSelected = currentType == ConnectionType.JMX && draft.isJmxLocalMode();
    jmxLocal.setSelected(jmxLocalSelected);
    jmxRemote.setSelected(!jmxLocalSelected);

    boolean osLocalSelected = currentType == ConnectionType.OS && draft.isOsLocalMode();
    osLocal.setSelected(osLocalSelected);
    osRemote.setSelected(!osLocalSelected);
    syncUrlEditable();

    jdbcUser.setText(draft.getConnUserName());
    jdbcJar.setText(draft.getConnJar());
    jdbcDriver.setText(draft.getConnDriver());
    jdbcPassword.setText("");

    if (source != null && currentType == ConnectionType.HTTP) {
      methodRadioButtonPanel.setSelectedRadioButton(source.getHttpMethod());
      parseRadioButtonPanel.setSelectedRadioButton(source.getParseType());
    }
    if (source != null && currentType == ConnectionType.JMX) {
      jmxUser.setText(source.getUserName());
      jmxPassword.setText("");
    }
    if (source != null && currentType == ConnectionType.OS) {
      osUser.setText(source.getUserName());
      osPassword.setText("");
    }

    cardLayout.show(cardsPanel, currentType.name());
  }

  public void applyTo(TemplateDraft draft) {
    draft.setConnName(connName.getText());
    boolean jmxLocalSelected = currentType == ConnectionType.JMX && jmxLocal.isSelected();
    boolean osLocalSelected = currentType == ConnectionType.OS && osLocal.isSelected();
    draft.setJmxLocalMode(jmxLocalSelected);
    draft.setOsLocalMode(osLocalSelected);
    draft.setConnUrl(jmxLocalSelected || osLocalSelected ? "" : connUrl.getText());
    draft.setConnUserName(currentType == ConnectionType.JMX ? jmxUser.getText()
                               : currentType == ConnectionType.OS ? osUser.getText()
                               : jdbcUser.getText());
    draft.setConnJar(jdbcJar.getText());
    draft.setConnDriver(jdbcDriver.getText());
  }

  private void syncUrlEditable() {
    boolean localMode = (currentType == ConnectionType.JMX && jmxLocal.isSelected())
        || (currentType == ConnectionType.OS && osLocal.isSelected());
    connUrl.setEditable(!localMode);
  }

  public void applyIssues(List<ValidationIssue> issues) {
    connName.setIssue(findIssue(issues, "conn.name"));
    boolean localMode = (currentType == ConnectionType.JMX && jmxLocal.isSelected())
        || (currentType == ConnectionType.OS && osLocal.isSelected());
    if (localMode) {
      connUrl.setIssue(null);
    } else {
      connUrl.setIssue(findIssue(issues, "conn.url"));
    }

    ValidationIssue jarIssue = findIssue(issues, "conn.jar");
    if (jarIssue != null && currentType == ConnectionType.JDBC) {
      FieldHighlighter.apply(jdbcJar, ValidationSeverity.WARNING, jarIssue.getMessage());
    } else {
      FieldHighlighter.clear(jdbcJar);
    }
  }

  private ValidationIssue findIssue(List<ValidationIssue> issues, String fieldKey) {
    return issues.stream()
        .filter(i -> i.getSection() == ValidationSection.CONNECTION && fieldKey.equals(i.getFieldKey()))
        .findFirst().orElse(null);
  }

  public Method getSelectedHttpMethod() {
    JRadioButton selected = GUIHelper.getSelectedButton(methodRadioButtonPanel.getButtonGroup());
    return selected == null ? Method.GET : Method.normalizedValueOf(selected.getText());
  }

  public ParseType getSelectedParseType() {
    JRadioButton selected = GUIHelper.getSelectedButton(parseRadioButtonPanel.getButtonGroup());
    return selected == null ? ParseType.JSON : ParseType.valueOf(selected.getText().toUpperCase());
  }

  public char[] getJmxPasswordChars() {
    return jmxPassword.getPassword();
  }

  public char[] getOsPasswordChars() {
    return osPassword.getPassword();
  }

  public char[] getJdbcPasswordChars() {
    return jdbcPassword.getPassword();
  }

  public ValidatedField getConnNameField() {
    return connName;
  }
}