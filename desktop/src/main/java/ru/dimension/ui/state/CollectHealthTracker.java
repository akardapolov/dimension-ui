package ru.dimension.ui.state;

import java.text.MessageFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.extern.log4j.Log4j2;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.prompt.Internationalization;

@Log4j2
public final class CollectHealthTracker {

  private static final CollectHealthTracker INSTANCE = new CollectHealthTracker();

  public static final double GAP_FACTOR = 2.0;
  public static final long STALLED_LAG_MULTIPLE = 3L;
  public static final long STALLED_MIN_LAG_MS = 30_000L;
  public static final long WARN_HOLD_MS = 180_000L;
  public static final int ERROR_TICKS_THRESHOLD = 2;
  public static final int DEFAULT_RECOVERY_TICKS = 10;

  private final Map<ProfileTaskQueryKey, Entry> entries = new ConcurrentHashMap<>();

  private volatile int recoveryTicks = DEFAULT_RECOVERY_TICKS;

  private CollectHealthTracker() {
  }

  public static CollectHealthTracker getInstance() {
    return INSTANCE;
  }

  public void setRecoveryTicks(int recoveryTicks) {
    this.recoveryTicks = Math.max(1, recoveryTicks);
  }

  public int getRecoveryTicks() {
    return recoveryTicks;
  }

  public void recordTick(ProfileTaskQueryKey key,
                         long lastDataTs,
                         long nowTs,
                         long periodMs,
                         String error) {
    Entry entry = entries.computeIfAbsent(key, k -> new Entry());

    CollectStatus status = entry.recordTick(lastDataTs, nowTs, periodMs, error);
    if (status == null) {
      return;
    }

    notifyListeners(key, entry, status);
  }

  private void notifyListeners(ProfileTaskQueryKey key,
                               Entry entry,
                               CollectStatus status) {
    for (CollectStatusListener listener : entry.getListeners()) {
      try {
        listener.onStatusChanged(status);
      } catch (RuntimeException e) {
        log.error("Failed to deliver collect status for {}", key, e);
      }
    }
  }

  public CollectStatus getStatus(ProfileTaskQueryKey key) {
    Entry entry = entries.get(key);
    if (entry == null) {
      return null;
    }
    return entry.getCurrent();
  }

  public void addListener(ProfileTaskQueryKey key,
                          CollectStatusListener listener) {
    entries.computeIfAbsent(key, k -> new Entry()).addListener(listener);
  }

  public void removeListener(ProfileTaskQueryKey key,
                             CollectStatusListener listener) {
    Entry entry = entries.get(key);
    if (entry != null) {
      entry.removeListener(listener);
    }
  }

  public void onError(ProfileTaskQueryKey key,
                      String error) {
    Entry entry = entries.computeIfAbsent(key, k -> new Entry());

    CollectStatus status = entry.recordError(error);
    if (status != null) {
      notifyListeners(key, entry, status);
    }
  }

  public void onSuccess(ProfileTaskQueryKey key) {
    Entry entry = entries.get(key);
    if (entry != null) {
      entry.clearChartError();
    }
  }

  public void remove(ProfileTaskQueryKey key) {
    entries.remove(key);
  }

  static String format(String key,
                       Object... args) {
    return MessageFormat.format(Internationalization.getInternationalizationBundle().getString(key), args);
  }

  private final class Entry {

    private final CopyOnWriteArrayList<CollectStatusListener> listeners = new CopyOnWriteArrayList<>();

    private long lastDataTs;
    private long lastAdvanceTs;
    private double emaIntervalMs;
    private int errorTicks;
    private String lastError;
    private String chartError;
    private long lastTickTs;
    private long periodMs;

    private CollectStatus current = CollectStatus.ok();
    private long holdUntilTs;
    private int okStreak;

    private CollectStatus recordTick(long lastDataTs,
                                     long nowTs,
                                     long periodMs,
                                     String loaderError) {
      synchronized (this) {
        this.lastTickTs = System.currentTimeMillis();
        this.periodMs = periodMs;

        String error = loaderError != null ? loaderError : chartError;

        boolean advanced = lastDataTs > this.lastDataTs;
        if (advanced) {
          if (this.lastDataTs > 0 && this.lastAdvanceTs > 0) {
            long interval = nowTs - this.lastAdvanceTs;
            if (interval > 0) {
              this.emaIntervalMs = this.emaIntervalMs <= 0
                  ? interval
                  : (this.emaIntervalMs + interval) / 2.0;
            }
          }
          this.lastAdvanceTs = nowTs;
        }
        this.lastDataTs = Math.max(this.lastDataTs, lastDataTs);

        if (error != null) {
          this.errorTicks++;
          this.lastError = error;
        } else {
          this.errorTicks = 0;
          this.lastError = null;
        }

        CollectState computed = computeState(nowTs, periodMs);

        if (computed != CollectState.OK) {
          this.okStreak = 0;
          this.holdUntilTs = nowTs + Math.max(WARN_HOLD_MS, recoveryTicks * periodMs);
        } else {
          this.okStreak++;
        }

        if (computed == CollectState.OK && nowTs < this.holdUntilTs && this.okStreak < recoveryTicks) {
          return null;
        }

        CollectStatus next = buildStatus(computed, nowTs, periodMs);
        if (next.state() == current.state()
            && next.message().equals(current.message())
            && next.lastTickTs() == current.lastTickTs()) {
          return null;
        }
        current = next;
        return next;
      }
    }

    private CollectStatus recordError(String error) {
      synchronized (this) {
        this.chartError = error;
        this.lastError = error;
        this.errorTicks = Math.max(this.errorTicks, ERROR_TICKS_THRESHOLD);
        this.okStreak = 0;
        this.holdUntilTs = System.currentTimeMillis() + WARN_HOLD_MS;

        CollectStatus next = buildStatus(CollectState.ERROR, System.currentTimeMillis(), 0);
        if (next.state() == current.state() && next.message().equals(current.message())) {
          return null;
        }
        current = next;
        return next;
      }
    }

    private void clearChartError() {
      synchronized (this) {
        this.chartError = null;
      }
    }

    private CollectState computeState(long nowTs,
                                      long periodMs) {
      if (errorTicks >= ERROR_TICKS_THRESHOLD) {
        return CollectState.ERROR;
      }

      if (lastDataTs <= 0) {
        return CollectState.OK;
      }

      long lagMs = nowTs - lastDataTs;
      double effectiveInterval = emaIntervalMs > 0 ? emaIntervalMs : periodMs;
      long stalledThreshold = Math.max(STALLED_LAG_MULTIPLE * (long) Math.max(effectiveInterval, (double) periodMs),
                                       STALLED_MIN_LAG_MS);
      if (lagMs > stalledThreshold) {
        return CollectState.STALLED;
      }

      if (emaIntervalMs > GAP_FACTOR * periodMs) {
        return CollectState.SLOW;
      }

      return CollectState.OK;
    }

    private CollectStatus buildStatus(CollectState state,
                                      long nowTs,
                                      long periodMs) {
      long lagMs = lastDataTs > 0 ? Math.max(0, nowTs - lastDataTs) : 0;
      double effectiveInterval = emaIntervalMs > 0 ? emaIntervalMs : periodMs;

      String message = switch (state) {
        case ERROR -> format("collectStatusError", lastError == null ? "" : lastError);
        case STALLED -> format("collectStatusStalled", Math.round(lagMs / 1000.0));
        case SLOW -> format("collectStatusSlow", Math.round(effectiveInterval / 1000.0));
        case OK -> "";
      };

      return CollectStatus.builder()
          .state(state)
          .lastDataTs(lastDataTs)
          .lagMs(lagMs)
          .typicalIntervalMs((long) effectiveInterval)
          .lastTickTs(lastTickTs)
          .periodMs(this.periodMs > 0 ? this.periodMs : periodMs)
          .message(message)
          .build();
    }

    private CollectStatus getCurrent() {
      synchronized (this) {
        return current;
      }
    }

    private void addListener(CollectStatusListener listener) {
      listeners.addIfAbsent(listener);
    }

    private void removeListener(CollectStatusListener listener) {
      listeners.remove(listener);
    }

    private List<CollectStatusListener> getListeners() {
      return listeners;
    }
  }
}
