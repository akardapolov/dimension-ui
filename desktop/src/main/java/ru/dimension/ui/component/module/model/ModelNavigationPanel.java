package ru.dimension.ui.component.module.model;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JToolTip;
import javax.swing.Popup;
import javax.swing.PopupFactory;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import ru.dimension.ui.helper.GUIHelper;
import ru.dimension.ui.laf.LaF;
import ru.dimension.ui.laf.LafColorGroup;
import ru.dimension.ui.manager.ProfileManager;
import ru.dimension.ui.model.ActionName;
import ru.dimension.ui.model.RunStatus;
import ru.dimension.ui.model.info.ProfileInfo;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.TaskInfo;
import ru.dimension.ui.view.icon.PreviewIcon;
import ru.dimension.ui.view.table.icon.ModelIconProviders;

public class ModelNavigationPanel extends JPanel {

  private static final String ICON_EXPANDED = "▾";
  private static final String ICON_COLLAPSED = "▸";
  private static final String CRUMB_SEPARATOR = "  ▸  ";
  private static final String CRUMB_EMPTY = "—";
  private static final int TOOLTIP_DELAY_MS = 5000;

  private static final int RUNNING_FRAME_MS = 100;
  private static final int RUNNING_PULSE_PERIOD_MS = 1600;

  private static final Color FALLBACK_ACCENT = new Color(0x4A90D9);
  private static final Color RUNNING_DOT_COLOR = new Color(0x22C55E);
  private static final Color STOPPED_DOT_COLOR = new Color(0xEF4444);

  private static final Icon NODE_ICON_PROFILE = ModelIconProviders.profileIcon();
  private static final Icon NODE_ICON_TASK = ModelIconProviders.taskIcon();
  private static final Icon NODE_ICON_QUERY = ModelIconProviders.queryIcon();

  public record Target(Kind kind, int profileId, int taskId, int queryId) {}

  public enum Kind { ROOT, PROFILE, TASK, QUERY }

  public interface NodeActionListener {
    void onStart(Target target);
    void onStop(Target target);
    void onPreview(Target target);
  }

  public interface NodePickListener {
    boolean isPicked(Target target);

    void setPicked(Target target, boolean picked);
  }

  private record NavNode(Kind kind, int profileId, int taskId, int queryId, String name) {
    String key() {
      return kind + ":" + profileId + ":" + taskId;
    }

    @Override
    public String toString() {
      return name;
    }
  }

  private record QueryItem(int id, String name) {}
  private record TaskItem(int id, String name, List<QueryItem> queries) {}
  private record ProfileItem(int id, String name, List<TaskItem> tasks) {}

  private final Consumer<Target> onNodeChosen;
  private final Consumer<Boolean> onCollapsedChanged;
  private NodeActionListener nodeActionListener;
  private NodePickListener nodePickListener;
  private String nodePickText = "Pick";
  private String nodeUnpickText = "Unpick";

  private final JButton toggleButton = new JButton(ICON_EXPANDED);
  private final JLabel crumbLabel = new JLabel(CRUMB_EMPTY);
  private final JTextField filterField = new JTextField();
  private final DefaultTreeModel treeModel =
      new DefaultTreeModel(new DefaultMutableTreeNode(new NavNode(Kind.ROOT, -1, -1, -1, "root")));
  private final JTree tree = new JTree(treeModel);
  private final JPanel body = new JPanel(new BorderLayout());

  private List<ProfileItem> snapshot = List.of();
  private final Set<String> expandedKeys = new HashSet<>();
  private final Set<Integer> runningProfileIds = new HashSet<>();

  private Color runningGlowColor;

  private boolean collapsed = false;
  private boolean adjusting = false;

  private int activeProfileId = -1;
  private int activeTaskId = -1;
  private int activeQueryId = -1;
  private Target chosen;

  private int hoverRow = -1;
  private Point hoverPoint;
  private Popup nodeTooltip;
  private final Timer tooltipTimer = new Timer(TOOLTIP_DELAY_MS, e -> showNodeTooltip());
  private final Timer runningTimer = new Timer(RUNNING_FRAME_MS, e -> {
    if (tree.isShowing()) {
      tree.repaint();
    }
  });

  public ModelNavigationPanel(Consumer<Target> onNodeChosen,
                              Consumer<Boolean> onCollapsedChanged) {
    super(new BorderLayout());
    this.onNodeChosen = onNodeChosen;
    this.onCollapsedChanged = onCollapsedChanged;

    toggleButton.setFocusable(false);
    toggleButton.setMargin(new Insets(0, 4, 0, 4));
    toggleButton.setPreferredSize(new Dimension(28, 22));
    toggleButton.setToolTipText("Collapse / expand navigation");
    toggleButton.addActionListener(e -> setCollapsed(!collapsed));

    crumbLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    crumbLabel.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
    crumbLabel.setMinimumSize(new Dimension(0, 0));
    crumbLabel.addMouseListener(new MouseAdapter() {
      @Override
      public void mouseClicked(MouseEvent e) {
        setCollapsed(!collapsed);
      }
    });

    JPanel header = new JPanel(new BorderLayout());
    header.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
    header.add(toggleButton, BorderLayout.WEST);
    header.add(crumbLabel, BorderLayout.CENTER);

    filterField.setToolTipText("Filter profiles / tasks / queries...");
    filterField.getDocument().addDocumentListener(new DocumentListener() {
      @Override public void insertUpdate(DocumentEvent e) { rebuildTree(); }
      @Override public void removeUpdate(DocumentEvent e) { rebuildTree(); }
      @Override public void changedUpdate(DocumentEvent e) { rebuildTree(); }
    });

    tree.setRootVisible(false);
    tree.setShowsRootHandles(true);
    tree.setToggleClickCount(1);
    tree.setExpandsSelectedPaths(false);
    tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
    tree.setCellRenderer(new NavRenderer());
    tree.addTreeSelectionListener(e -> {
      if (adjusting) return;
      Object last = tree.getLastSelectedPathComponent();
      if (last instanceof DefaultMutableTreeNode node
          && node.getUserObject() instanceof NavNode nav
          && nav.kind() != Kind.ROOT) {
        Target target = new Target(nav.kind(), nav.profileId(), nav.taskId(), nav.queryId());
        chosen = target;
        this.onNodeChosen.accept(target);
        if (nav.kind() == Kind.PROFILE) {
          SwingUtilities.invokeLater(() -> expandTaskOfProfile(nav.profileId()));
        }
      }
    });
    tree.addTreeExpansionListener(new TreeExpansionListener() {
      @Override public void treeExpanded(TreeExpansionEvent e) { trackExpansion(e.getPath(), true); }
      @Override public void treeCollapsed(TreeExpansionEvent e) { trackExpansion(e.getPath(), false); }
    });

    tooltipTimer.setRepeats(false);
    tooltipTimer.stop();

    MouseAdapter treeMouseHandler = new MouseAdapter() {
      @Override
      public void mouseMoved(MouseEvent e) {
        hoverPoint = e.getPoint();
        int row = rowAt(e.getPoint());
        if (row != hoverRow) {
          hoverRow = row;
          hideNodeTooltip();
          tree.repaint();
          if (isQueryRow(row)) {
            tooltipTimer.restart();
          } else {
            tooltipTimer.stop();
          }
        }
      }

      @Override
      public void mouseExited(MouseEvent e) {
        hoverRow = -1;
        hoverPoint = null;
        tooltipTimer.stop();
        hideNodeTooltip();
        tree.repaint();
      }

      @Override
      public void mousePressed(MouseEvent e) {
        tooltipTimer.stop();
        hideNodeTooltip();
        if (e.isPopupTrigger()) {
          showNodePopup(e);
        }
      }

      @Override
      public void mouseReleased(MouseEvent e) {
        if (e.isPopupTrigger()) {
          showNodePopup(e);
        }
      }
    };
    tree.addMouseListener(treeMouseHandler);
    tree.addMouseMotionListener(treeMouseHandler);

    JScrollPane scroll = new JScrollPane(tree);
    scroll.setPreferredSize(new Dimension(200, 220));
    scroll.addMouseWheelListener(e -> {
      tooltipTimer.stop();
      hideNodeTooltip();
    });

    body.add(filterField, BorderLayout.NORTH);
    body.add(scroll, BorderLayout.CENTER);

    add(header, BorderLayout.NORTH);
    add(body, BorderLayout.CENTER);
  }

  public boolean isCollapsed() {
    return collapsed;
  }

  public void setNodeActionListener(NodeActionListener nodeActionListener) {
    this.nodeActionListener = nodeActionListener;
  }

  public void setNodePickListener(NodePickListener nodePickListener, String pickText, String unpickText) {
    this.nodePickListener = nodePickListener;
    this.nodePickText = pickText;
    this.nodeUnpickText = unpickText;
  }

  public void setCollapsed(boolean value) {
    if (collapsed == value) return;
    collapsed = value;
    tooltipTimer.stop();
    hideNodeTooltip();
    body.setVisible(!value);
    toggleButton.setText(value ? ICON_COLLAPSED : ICON_EXPANDED);
    revalidate();
    onCollapsedChanged.accept(value);
  }

  public void reload(ProfileManager pm) {
    if (!SwingUtilities.isEventDispatchThread()) {
      SwingUtilities.invokeLater(() -> reload(pm));
      return;
    }
    List<ProfileItem> profiles = new ArrayList<>();
    Set<Integer> running = new HashSet<>();
    for (ProfileInfo p : pm.getProfileInfoList()) {
      if (RunStatus.RUNNING.equals(p.getStatus())) {
        running.add(p.getId());
      }
      List<TaskItem> tasks = new ArrayList<>();
      for (int taskId : p.getTaskInfoList() != null ? p.getTaskInfoList() : List.<Integer>of()) {
        TaskInfo t = pm.getTaskInfoById(taskId);
        if (t == null) continue;
        List<QueryItem> queries = new ArrayList<>();
        for (int queryId : t.getQueryInfoList() != null ? t.getQueryInfoList() : List.<Integer>of()) {
          QueryInfo q = pm.getQueryInfoById(queryId);
          if (q != null) queries.add(new QueryItem(q.getId(), q.getName()));
        }
        tasks.add(new TaskItem(t.getId(), t.getName(), queries));
      }
      profiles.add(new ProfileItem(p.getId(), p.getName(), tasks));
    }
    snapshot = profiles;
    runningProfileIds.clear();
    runningProfileIds.addAll(running);
    updateRunningTimer();
    rebuildTree();
    updateCrumb();
  }

  public void setProfileRunning(int profileId, boolean running) {
    if (!SwingUtilities.isEventDispatchThread()) {
      SwingUtilities.invokeLater(() -> setProfileRunning(profileId, running));
      return;
    }
    boolean changed = running ? runningProfileIds.add(profileId) : runningProfileIds.remove(profileId);
    if (!changed) return;
    updateRunningTimer();
    tree.repaint();
  }

  private void updateRunningTimer() {
    if (runningProfileIds.isEmpty()) {
      runningTimer.stop();
    } else {
      runningTimer.start();
    }
  }

  public void setActivePath(int profileId, int taskId, int queryId) {
    setActivePath(profileId, taskId, queryId, true);
  }

  public void setActivePath(int profileId, int taskId, int queryId, boolean reveal) {
    activeProfileId = profileId;
    activeTaskId = taskId;
    activeQueryId = queryId;
    updateCrumb();
    if (reveal) {
      adjusting = true;
      try {
        revealActiveInTree();
      } finally {
        adjusting = false;
      }
    }
    tree.repaint();
  }

  public void clearActivePath() {
    activeProfileId = -1;
    activeTaskId = -1;
    activeQueryId = -1;
    chosen = null;
    updateCrumb();
    adjusting = true;
    try {
      tree.clearSelection();
    } finally {
      adjusting = false;
    }
    tree.repaint();
  }

  private void rebuildTree() {
    String f = filterField.getText().trim().toLowerCase(Locale.ROOT);

    DefaultMutableTreeNode root =
        new DefaultMutableTreeNode(new NavNode(Kind.ROOT, -1, -1, -1, "root"));

    for (ProfileItem p : snapshot) {
      boolean pHit = f.isEmpty() || contains(p.name(), f);
      DefaultMutableTreeNode pNode =
          new DefaultMutableTreeNode(new NavNode(Kind.PROFILE, p.id(), -1, -1, p.name()));

      for (TaskItem t : p.tasks()) {
        boolean tHit = pHit || contains(t.name(), f);
        DefaultMutableTreeNode tNode =
            new DefaultMutableTreeNode(new NavNode(Kind.TASK, p.id(), t.id(), -1, t.name()));

        for (QueryItem q : t.queries()) {
          if (tHit || contains(q.name(), f)) {
            tNode.add(new DefaultMutableTreeNode(
                new NavNode(Kind.QUERY, p.id(), t.id(), q.id(), q.name())));
          }
        }
        if (tHit || tNode.getChildCount() > 0) pNode.add(tNode);
      }
      if (pHit || pNode.getChildCount() > 0) root.add(pNode);
    }

    Set<String> keysToRestore = new HashSet<>(expandedKeys);
    boolean filtering = !f.isEmpty();

    hoverRow = -1;
    hoverPoint = null;
    tooltipTimer.stop();
    hideNodeTooltip();

    adjusting = true;
    try {
      treeModel.setRoot(root);
      if (filtering) {
        expandAllRows();
      } else {
        restoreExpansion(root, keysToRestore);
      }
      restoreChosenSelection();
    } finally {
      adjusting = false;
    }
  }

  private static boolean contains(String text, String lowerFilter) {
    return text != null && text.toLowerCase(Locale.ROOT).contains(lowerFilter);
  }

  private void expandAllRows() {
    DefaultMutableTreeNode root = (DefaultMutableTreeNode) treeModel.getRoot();
    Enumeration<?> en = root.depthFirstEnumeration();
    while (en.hasMoreElements()) {
      DefaultMutableTreeNode n = (DefaultMutableTreeNode) en.nextElement();
      if (!n.isLeaf()) {
        tree.expandPath(new TreePath(n.getPath()));
      }
    }
  }

  private void restoreExpansion(DefaultMutableTreeNode root, Set<String> keys) {
    Enumeration<?> en = root.depthFirstEnumeration();
    while (en.hasMoreElements()) {
      DefaultMutableTreeNode n = (DefaultMutableTreeNode) en.nextElement();
      if (n.getUserObject() instanceof NavNode nav
          && nav.kind() != Kind.ROOT
          && keys.contains(nav.key())
          && !n.isLeaf()) {
        tree.expandPath(new TreePath(n.getPath()));
      }
    }
  }

  private void trackExpansion(TreePath path, boolean expanded) {
    if (!filterField.getText().isBlank()) return;
    Object o = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
    if (o instanceof NavNode nav && nav.kind() != Kind.ROOT) {
      if (expanded) expandedKeys.add(nav.key());
      else expandedKeys.remove(nav.key());
    }
  }

  private void restoreChosenSelection() {
    if (chosen == null) {
      tree.clearSelection();
      return;
    }
    Target c = chosen;
    DefaultMutableTreeNode node = findNode(nav ->
        nav.kind() == c.kind()
            && nav.profileId() == c.profileId()
            && nav.taskId() == c.taskId()
            && nav.queryId() == c.queryId());
    if (node == null) {
      tree.clearSelection();
      return;
    }
    TreePath path = new TreePath(node.getPath());
    if (!tree.isVisible(path)) {
      tree.clearSelection();
      return;
    }
    tree.setSelectionPath(path);
  }

  private void revealActiveInTree() {
    DefaultMutableTreeNode node = findActiveNode();
    if (node == null) {
      if (activeProfileId < 0) {
        chosen = null;
      }
      tree.clearSelection();
      return;
    }
    TreePath path = new TreePath(node.getPath());
    tree.expandPath(path.getParentPath());
    tree.setSelectionPath(path);
    if (node.getUserObject() instanceof NavNode nav) {
      chosen = new Target(nav.kind(), nav.profileId(), nav.taskId(), nav.queryId());
    }
    scrollRowVertically(tree.getRowForPath(path));
  }

  private void expandTaskOfProfile(int profileId) {
    DefaultMutableTreeNode profileNode = findNode(nav ->
        nav.kind() == Kind.PROFILE && nav.profileId() == profileId);
    if (profileNode == null || !tree.isExpanded(new TreePath(profileNode.getPath()))) return;

    DefaultMutableTreeNode taskNode = null;
    if (activeProfileId == profileId && activeTaskId >= 0) {
      taskNode = findNode(nav ->
          nav.kind() == Kind.TASK
              && nav.profileId() == profileId
              && nav.taskId() == activeTaskId);
    }
    if (taskNode == null || taskNode.isLeaf()) {
      taskNode = null;
      for (int i = 0; i < profileNode.getChildCount(); i++) {
        DefaultMutableTreeNode child = (DefaultMutableTreeNode) profileNode.getChildAt(i);
        if (!child.isLeaf()) {
          taskNode = child;
          break;
        }
      }
    }
    if (taskNode != null) {
      tree.expandPath(new TreePath(taskNode.getPath()));
    }
  }

  private void scrollRowVertically(int row) {
    if (row < 0) return;
    Rectangle bounds = tree.getRowBounds(row);
    if (bounds == null) return;
    Rectangle visible = tree.getVisibleRect();
    if (bounds.y >= visible.y && bounds.y + bounds.height <= visible.y + visible.height) {
      return;
    }
    tree.scrollRectToVisible(new Rectangle(visible.x, bounds.y, visible.width, bounds.height));
  }

  private int rowAt(Point p) {
    int row = tree.getClosestRowForLocation(p.x, p.y);
    if (row < 0) return -1;
    Rectangle r = tree.getRowBounds(row);
    if (r == null || p.y < r.y || p.y >= r.y + r.height) return -1;
    return row;
  }

  private boolean isQueryRow(int row) {
    if (row < 0) return false;
    TreePath path = tree.getPathForRow(row);
    if (path == null) return false;
    Object o = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
    return o instanceof NavNode nav && nav.kind() == Kind.QUERY;
  }

  private String nodeDisplayName(int row) {
    if (row < 0) return null;
    TreePath path = tree.getPathForRow(row);
    if (path == null) return null;
    Object o = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
    return o instanceof NavNode nav ? nav.name() : null;
  }

  private void showNodeTooltip() {
    if (hoverRow < 0 || hoverPoint == null || !tree.isShowing() || !isQueryRow(hoverRow)) return;
    String name = nodeDisplayName(hoverRow);
    if (name == null || name.isEmpty()) return;

    hideNodeTooltip();

    JToolTip tip = new JToolTip();
    tip.setComponent(tree);
    tip.setTipText(name);

    Point screen = new Point(hoverPoint);
    SwingUtilities.convertPointToScreen(screen, tree);
    nodeTooltip = PopupFactory.getSharedInstance().getPopup(tree, tip, screen.x + 20, screen.y);
    nodeTooltip.show();
  }

  private void hideNodeTooltip() {
    if (nodeTooltip != null) {
      nodeTooltip.hide();
      nodeTooltip = null;
    }
  }

  private void showNodePopup(MouseEvent e) {
    int row = rowAt(e.getPoint());
    if (row < 0) return;
    TreePath path = tree.getPathForRow(row);
    if (path == null) return;
    Object o = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
    if (!(o instanceof NavNode nav) || nav.kind() == Kind.ROOT) return;

    boolean hasActionMenu = nodeActionListener != null;
    boolean hasPickMenu = nav.kind() == Kind.QUERY && nodePickListener != null;
    if (!hasActionMenu && !hasPickMenu) return;

    tree.setSelectionPath(path);

    JPopupMenu menu = new JPopupMenu();

    if (hasActionMenu) {
      Target clicked = new Target(nav.kind(), nav.profileId(), nav.taskId(), nav.queryId());
      Target previewTarget = resolvePreviewTarget(nav);
      boolean running = runningProfileIds.contains(nav.profileId());

      JMenuItem startItem = new JMenuItem(ActionName.START.getDescription(), GUIHelper.loadIcon("/icons/start.png"));
      startItem.setEnabled(!running);
      startItem.addActionListener(ev -> nodeActionListener.onStart(clicked));

      JMenuItem stopItem = new JMenuItem(ActionName.STOP.getDescription(), GUIHelper.loadIcon("/icons/stop.png"));
      stopItem.setEnabled(running);
      stopItem.addActionListener(ev -> nodeActionListener.onStop(clicked));

      JMenuItem previewItem = new JMenuItem(ActionName.PREVIEW.getDescription(), new PreviewIcon(16));
      previewItem.setEnabled(previewTarget != null);
      previewItem.addActionListener(ev -> nodeActionListener.onPreview(previewTarget));

      menu.add(startItem);
      menu.add(stopItem);
      menu.addSeparator();
      menu.add(previewItem);
    }

    if (hasPickMenu) {
      Target queryTarget = new Target(Kind.QUERY, nav.profileId(), nav.taskId(), nav.queryId());
      boolean picked = nodePickListener.isPicked(queryTarget);
      JMenuItem pickItem = new JMenuItem(picked ? nodeUnpickText : nodePickText);
      pickItem.addActionListener(ev -> nodePickListener.setPicked(queryTarget, !picked));
      if (hasActionMenu) {
        menu.addSeparator();
      }
      menu.add(pickItem);
    }

    menu.show(tree, e.getX(), e.getY());
  }

  private Target resolvePreviewTarget(NavNode nav) {
    return switch (nav.kind()) {
      case QUERY -> new Target(Kind.QUERY, nav.profileId(), nav.taskId(), nav.queryId());
      case TASK -> resolvePreviewTarget(nav.profileId(), nav.taskId());
      case PROFILE -> resolvePreviewTarget(nav.profileId(), -1);
      default -> null;
    };
  }

  private Target resolvePreviewTarget(int profileId, int taskId) {
    for (ProfileItem p : snapshot) {
      if (p.id() != profileId) continue;
      for (TaskItem t : p.tasks()) {
        if (taskId >= 0 && t.id() != taskId) continue;
        if (!t.queries().isEmpty()) {
          QueryItem q = t.queries().get(0);
          return new Target(Kind.QUERY, p.id(), t.id(), q.id());
        }
      }
      return null;
    }
    return null;
  }

  private DefaultMutableTreeNode findActiveNode() {
    if (activeQueryId >= 0) {
      DefaultMutableTreeNode node = findNode(nav ->
          nav.kind() == Kind.QUERY
              && nav.profileId() == activeProfileId
              && nav.taskId() == activeTaskId
              && nav.queryId() == activeQueryId);
      if (node != null) return node;
    }
    if (activeTaskId >= 0) {
      DefaultMutableTreeNode node = findNode(nav ->
          nav.kind() == Kind.TASK
              && nav.profileId() == activeProfileId
              && nav.taskId() == activeTaskId);
      if (node != null) return node;
    }
    if (activeProfileId >= 0) {
      return findNode(nav ->
          nav.kind() == Kind.PROFILE
              && nav.profileId() == activeProfileId);
    }
    return null;
  }

  private DefaultMutableTreeNode findNode(Predicate<NavNode> match) {
    DefaultMutableTreeNode root = (DefaultMutableTreeNode) treeModel.getRoot();
    Enumeration<?> en = root.depthFirstEnumeration();
    while (en.hasMoreElements()) {
      DefaultMutableTreeNode n = (DefaultMutableTreeNode) en.nextElement();
      if (n.getUserObject() instanceof NavNode nav && match.test(nav)) {
        return n;
      }
    }
    return null;
  }

  private void updateCrumb() {
    String text = CRUMB_EMPTY;
    for (ProfileItem p : snapshot) {
      if (p.id() != activeProfileId) continue;
      text = p.name();
      for (TaskItem t : p.tasks()) {
        if (t.id() != activeTaskId) continue;
        text += CRUMB_SEPARATOR + t.name();
        for (QueryItem q : t.queries()) {
          if (q.id() == activeQueryId) {
            text += CRUMB_SEPARATOR + q.name();
            break;
          }
        }
        break;
      }
      break;
    }
    crumbLabel.setText(text);
    crumbLabel.setToolTipText(text);
  }

  private boolean isOnActivePath(NavNode n) {
    return switch (n.kind()) {
      case PROFILE -> activeProfileId >= 0 && n.profileId() == activeProfileId;
      case TASK -> activeTaskId >= 0
          && n.profileId() == activeProfileId && n.taskId() == activeTaskId;
      case QUERY -> activeQueryId >= 0
          && n.profileId() == activeProfileId
          && n.taskId() == activeTaskId
          && n.queryId() == activeQueryId;
      default -> false;
    };
  }

  private Color glowColor() {
    if (runningGlowColor == null) {
      runningGlowColor = dominantColor(NODE_ICON_PROFILE);
    }
    return runningGlowColor;
  }

  private Color dominantColor(Icon icon) {
    if (icon == null || icon.getIconWidth() <= 0 || icon.getIconHeight() <= 0) {
      return FALLBACK_ACCENT;
    }
    try {
      int w = icon.getIconWidth();
      int h = icon.getIconHeight();
      BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = img.createGraphics();
      try {
        icon.paintIcon(tree, g, 0, 0);
      } finally {
        g.dispose();
      }

      long sr = 0, sg = 0, sb = 0;
      int sat = 0;
      long ar = 0, ag = 0, ab = 0;
      int all = 0;
      float[] hsb = new float[3];

      for (int y = 0; y < h; y++) {
        for (int x = 0; x < w; x++) {
          int argb = img.getRGB(x, y);
          if ((argb >>> 24) < 128) continue;
          int r = (argb >> 16) & 0xFF;
          int gr = (argb >> 8) & 0xFF;
          int b = argb & 0xFF;
          ar += r; ag += gr; ab += b; all++;
          Color.RGBtoHSB(r, gr, b, hsb);
          if (hsb[1] >= 0.25f && hsb[2] >= 0.2f) {
            sr += r; sg += gr; sb += b; sat++;
          }
        }
      }
      if (sat > 0) {
        return new Color((int) (sr / sat), (int) (sg / sat), (int) (sb / sat));
      }
      if (all > 0) {
        return new Color((int) (ar / all), (int) (ag / all), (int) (ab / all));
      }
    } catch (RuntimeException ignored) {
    }
    return FALLBACK_ACCENT;
  }

  private static Color withAlpha(Color c, int alpha) {
    return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
  }

  private class NavRenderer extends DefaultTreeCellRenderer {

    private Font baseFont;
    private Font fontSource;
    private Font boldFont;
    private Font boldUnderlineFont;
    private boolean profileNode;
    private boolean running;
    private int runningPhaseOffset;

    @Override
    public Component getTreeCellRendererComponent(JTree t, Object value, boolean sel,
                                                  boolean exp, boolean leaf, int row,
                                                  boolean hasFocus) {
      super.getTreeCellRendererComponent(t, value, sel, exp, leaf, row, hasFocus);
      baseFont = t.getFont();
      if (fontSource != baseFont) {
        fontSource = baseFont;
        boldFont = baseFont.deriveFont(Font.BOLD);
        Map<TextAttribute, Object> attrs = new HashMap<>();
        attrs.put(TextAttribute.WEIGHT, TextAttribute.WEIGHT_BOLD);
        attrs.put(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON);
        boldUnderlineFont = baseFont.deriveFont(attrs);
      }
      profileNode = false;
      running = false;
      runningPhaseOffset = 0;
      if (value instanceof DefaultMutableTreeNode n && n.getUserObject() instanceof NavNode nav) {
        boolean onPath = isOnActivePath(nav);
        if (onPath && nav.kind() == Kind.QUERY) {
          setFont(boldUnderlineFont);
        } else {
          setFont(onPath ? boldFont : baseFont);
        }
        setIcon(switch (nav.kind()) {
          case PROFILE -> NODE_ICON_PROFILE;
          case TASK -> NODE_ICON_TASK;
          case QUERY -> NODE_ICON_QUERY;
          default -> null;
        });
        if (nav.kind() == Kind.PROFILE) {
          profileNode = true;
          if (runningProfileIds.contains(nav.profileId())) {
            running = true;
            runningPhaseOffset = (nav.profileId() % 16) * RUNNING_PULSE_PERIOD_MS / 16;
          }
        }
      }

      if (!sel && row == hoverRow) {
        setBackgroundNonSelectionColor(
            LaF.getBackgroundColor(LafColorGroup.TABLE_ROW_HOVER_PICK, LaF.getLafType()));
      } else {
        setBackgroundNonSelectionColor(null);
      }
      return this;
    }

    @Override
    public void paint(Graphics g) {
      super.paint(g);
      if (!profileNode) return;
      Icon icon = getIcon();
      if (icon == null) return;

      Graphics2D g2 = (Graphics2D) g.create();
      try {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Insets ins = getInsets();
        int insLeft = ins == null ? 0 : ins.left;
        int insTop = ins == null ? 0 : ins.top;
        int insBottom = ins == null ? 0 : ins.bottom;
        int iconX = insLeft;
        int iconY = insTop + (getHeight() - insTop - insBottom - icon.getIconHeight()) / 2;
        int dx = iconX + icon.getIconWidth() - 2;

        if (running) {
          Color glow = glowColor();
          double phase = ((System.currentTimeMillis() + runningPhaseOffset) % RUNNING_PULSE_PERIOD_MS)
              / (double) RUNNING_PULSE_PERIOD_MS;
          double pulse = 0.5 + 0.5 * Math.sin(2.0 * Math.PI * phase);

          int cx = iconX + icon.getIconWidth() / 2;
          int cy = iconY + icon.getIconHeight() / 2;

          int r = icon.getIconWidth() / 2 + 1 + (int) Math.round(2.5 * pulse);
          int maxR = Math.max(2, getHeight() / 2 - 1);
          if (r > maxR) {
            r = maxR;
          }
          g2.setColor(withAlpha(glow, (int) Math.round(25 + 55 * pulse)));
          g2.fillOval(cx - r, cy - r, 2 * r, 2 * r);

          int dr = 2 + (int) Math.round(pulse);
          int dy = Math.max(iconY + 2, dr + 1);
          g2.setColor(withAlpha(RUNNING_DOT_COLOR, (int) Math.round(120 + 120 * pulse)));
          g2.fillOval(dx - dr, dy - dr, 2 * dr, 2 * dr);
          g2.setColor(withAlpha(RUNNING_DOT_COLOR, 255));
          g2.setStroke(new BasicStroke(0.8f));
          g2.drawOval(dx - dr, dy - dr, 2 * dr, 2 * dr);
        } else {
          int dr = 3;
          int dy = Math.max(iconY + 2, dr + 1);
          g2.setColor(STOPPED_DOT_COLOR);
          g2.fillOval(dx - dr, dy - dr, 2 * dr, 2 * dr);
          g2.setColor(STOPPED_DOT_COLOR.darker());
          g2.setStroke(new BasicStroke(0.8f));
          g2.drawOval(dx - dr, dy - dr, 2 * dr, 2 * dr);
        }
      } finally {
        g2.dispose();
      }
    }

    @Override
    public Dimension getPreferredSize() {
      Dimension d = super.getPreferredSize();
      String text = getText();
      if (text == null || text.isEmpty() || baseFont == null) {
        return d;
      }
      FontMetrics boldFm = getFontMetrics(boldFont != null ? boldFont : baseFont.deriveFont(Font.BOLD));
      FontMetrics curFm = getFontMetrics(getFont());
      int extra = Math.max(0, boldFm.stringWidth(text) - curFm.stringWidth(text));
      return new Dimension(d.width + extra + 4, d.height);
    }
  }
}
