package ru.dimension.ui.component.chart.realtime;

import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import lombok.extern.log4j.Log4j2;
import org.jfree.chart.util.IDetailPanel;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.component.chart.ChartConfig;
import ru.dimension.ui.component.chart.FunctionDataHandler;
import ru.dimension.ui.component.chart.SCP;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.state.CollectHealthTracker;

@Log4j2
public abstract class RealtimeSCP extends SCP {

  protected final AtomicBoolean reinitInProgress = new AtomicBoolean(false);
  protected final ReentrantLock dataUpdateLock = new ReentrantLock();

  protected FunctionDataHandler dataHandler;

  private int consecutiveLoadErrors = 0;

  public RealtimeSCP(ChartConfig config, ProfileTaskQueryKey profileTaskQueryKey) {
    super(config, profileTaskQueryKey);
  }

  protected void reportRealtimeLoadSuccess() {
    consecutiveLoadErrors = 0;
    CollectHealthTracker.getInstance().onSuccess(profileTaskQueryKey);
  }

  protected void reportRealtimeLoadError(String context,
                                         Exception e) {
    if (consecutiveLoadErrors == 0) {
      log.error("{}: {}", context, e.toString(), e);
    } else {
      log.warn("{}: {} ({} consecutive failures)", context, e.toString(), consecutiveLoadErrors);
    }
    consecutiveLoadErrors++;
    CollectHealthTracker.getInstance().onError(profileTaskQueryKey, e.toString());
  }

  protected List<String> getCheckBoxSelected() {
    if (seriesSelectionPanel == null) {
      return new ArrayList<>();
    }
    return seriesSelectionPanel.getCheckBoxSelected();
  }

  protected void initializeWithSeriesTable() {
    this.setLayout(new BorderLayout());
    this.add(stackedChart.getChartPanel(), BorderLayout.CENTER);
    this.add(seriesSelectionPanel, BorderLayout.EAST);
  }

  protected abstract void reloadDataForCurrentRange();

  public abstract void reinitializeChartInCustomMode();

  public abstract void requestCustomMode();

  protected final void runCustomModeReinitialization(Runnable task) {
    if (!reinitInProgress.compareAndSet(false, true)) {
      return;
    }

    try {
      task.run();
    } finally {
      reinitInProgress.set(false);
    }
  }

  protected final void scheduleCustomModeReinitialization(Runnable task) {
    if (!reinitInProgress.compareAndSet(false, true)) {
      return;
    }

    if (executorService.isShutdown()) {
      reinitInProgress.set(false);
      return;
    }

    try {
      executorService.submit(() -> {
        try {
          task.run();
        } catch (Exception e) {
          log.error("Error reinitializing chart in custom mode", e);
        } finally {
          reinitInProgress.set(false);
        }
      });
    } catch (RuntimeException e) {
      reinitInProgress.set(false);
      log.error("Error scheduling chart reinitialization", e);
    }
  }

  public abstract Map<CProfile, LinkedHashSet<String>> getFilter();

  @Override
  public void addChartListenerReleaseMouse(IDetailPanel iDetailPanel) {
    stackedChart.addChartListenerReleaseMouse(iDetailPanel);
  }

  @Override
  public void removeChartListenerReleaseMouse(IDetailPanel iDetailPanel) {
    stackedChart.removeChartListenerReleaseMouse(iDetailPanel);
  }
}