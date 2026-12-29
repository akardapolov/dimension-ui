package ru.dimension.ui.component.module.charts;

import static ru.dimension.ui.helper.ProgressBarHelper.createProgressBar;
import static ru.dimension.ui.laf.LafColorGroup.REPORT;

import java.awt.Component;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.border.EtchedBorder;
import lombok.extern.log4j.Log4j2;
import org.jdesktop.swingx.JXTaskPaneContainer;
import org.jdesktop.swingx.VerticalLayout;
import org.painlessgridbag.PainlessGridBag;
import ru.dimension.ui.component.module.chart.ChartModule;
import ru.dimension.ui.helper.ChartCardRevealHelper;
import ru.dimension.ui.helper.GUIHelper;
import ru.dimension.ui.helper.PGHelper;
import ru.dimension.ui.helper.SwingTaskRunner;
import ru.dimension.ui.laf.LaF;

@Log4j2
public class ChartsView extends JPanel {
  private static final int MIN_FILL_HEIGHT = 300;

  private final JXTaskPaneContainer cardContainer;
  private final JScrollPane cardScrollPane;
  private final JPanel cardPanel;
  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private int lastFill = -1;

  public ChartsView() {
    cardContainer = new JXTaskPaneContainer();
    LaF.setBackgroundColor(REPORT, cardContainer);
    cardContainer.setBackgroundPainter(null);

    cardScrollPane = new JScrollPane();
    GUIHelper.setScrolling(cardScrollPane);

    cardPanel = new JPanel(new VerticalLayout());
    LaF.setBackgroundColor(REPORT, cardPanel);
    cardPanel.add(cardContainer);

    cardScrollPane.setViewportView(cardPanel);

    cardScrollPane.getViewport().addComponentListener(new ComponentAdapter() {
      @Override
      public void componentResized(ComponentEvent e) {
        updateFill();
      }
    });

    setBorder(new EtchedBorder());

    PainlessGridBag gbl = new PainlessGridBag(this, PGHelper.getPGConfig(), false);
    gbl.row().cellXYRemainder(cardScrollPane).fillXY();
    gbl.done();
  }

  private int computeFill() {
    int extent = cardScrollPane.getViewport().getExtentSize().height;
    if (extent <= 0) {
      return -1;
    }
    Insets cp = cardPanel.getInsets();
    Insets cc = cardContainer.getInsets();
    int available = extent - cp.top - cp.bottom - cc.top - cc.bottom;
    return Math.max(MIN_FILL_HEIGHT, available);
  }

  private void updateFill() {
    int target = computeFill();
    if (target <= 0 || target == lastFill) {
      return;
    }
    lastFill = target;
    for (Component card : cardContainer.getComponents()) {
      if (card instanceof ChartModule module) {
        module.setFillHeight(target);
      }
    }
    cardContainer.revalidate();
  }

  public void addChartCard(ChartModule taskPane,
                           BiConsumer<ChartModule, Exception> onComplete) {

    addTaskPane(taskPane);

    SwingTaskRunner.runWithProgress(
        taskPane,
        executor,
        taskPane::initializeUI,
        e -> {
          removeTaskPane(taskPane);
          onComplete.accept(null, e);
        },
        () -> createProgressBar("Loading, please wait..."),
        () -> {
          onComplete.accept(taskPane, null);
          SwingUtilities.invokeLater(() -> taskPane.applyDividersOnce(false));
        }
    );
  }

  public void removeChartCard(ChartModule taskPane) {
    if (taskPane != null) {
      cardContainer.remove(taskPane);
      cardContainer.revalidate();
      cardContainer.repaint();
    }

    for (Component comp : cardContainer.getComponents()) {
      if (comp instanceof ChartModule chartModule) {
        log.info("Task pane: {}", chartModule.getTitle());
      }
    }
  }

  void revealChartCard(ChartModule taskPane) {
    ChartCardRevealHelper.revealCentered(taskPane, cardScrollPane.getViewport());
  }

  private void addTaskPane(ChartModule taskPane) {
    if (lastFill > 0) {
      taskPane.setFillHeight(lastFill);
    }
    cardContainer.add(taskPane);
    cardContainer.revalidate();
    cardContainer.repaint();
  }

  private void removeTaskPane(ChartModule taskPane) {
    cardContainer.remove(taskPane);
    cardContainer.revalidate();
    cardContainer.repaint();
  }
}
