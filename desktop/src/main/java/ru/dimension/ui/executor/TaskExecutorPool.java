package ru.dimension.ui.executor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.extern.log4j.Log4j2;
import ru.dimension.ui.model.ProfileTaskQueryKey;

@Log4j2
@Singleton
public class TaskExecutorPool {

  private final Map<ProfileTaskQueryKey, TaskExecutor> taskExecutorMap = new ConcurrentHashMap<>();

  @Inject
  public TaskExecutorPool() {
  }

  public void add(ProfileTaskQueryKey profileTaskQueryKey,
                  TaskExecutor taskExecutor) {
    if (taskExecutorMap.putIfAbsent(profileTaskQueryKey, taskExecutor) != null) {
      throw new IllegalStateException("Task executor already exists for " + profileTaskQueryKey + ", stop it first");
    }
  }

  public TaskExecutor get(ProfileTaskQueryKey profileTaskQueryKey) {
    return taskExecutorMap.get(profileTaskQueryKey);
  }

  public void stop(ProfileTaskQueryKey profileTaskQueryKey) {
    TaskExecutor executor = taskExecutorMap.remove(profileTaskQueryKey);
    if (executor != null) {
      executor.stop();
      log.info("Stopped task executor for {}", profileTaskQueryKey);
    } else {
      log.warn("Not found running task executor for {}", profileTaskQueryKey);
      log.debug("Available executors: {}", taskExecutorMap.keySet());
    }
  }

  /** Removes without stopping. The caller must call {@link TaskExecutor#stop()}. */
  public TaskExecutor remove(ProfileTaskQueryKey profileTaskQueryKey) {
    return taskExecutorMap.remove(profileTaskQueryKey);
  }

  /** Stops every executor in the pool, regardless of profile state. */
  public void stopAll() {
    stopAll(new ArrayList<>(taskExecutorMap.keySet()));
  }

  public void stopByProfile(int profileId) {
    List<ProfileTaskQueryKey> keys = taskExecutorMap.keySet().stream()
        .filter(k -> k.getProfileId() == profileId)
        .toList();
    stopAll(keys);
  }

  public boolean hasProfile(int profileId) {
    return taskExecutorMap.keySet().stream().anyMatch(k -> k.getProfileId() == profileId);
  }

  public void stopAll(List<ProfileTaskQueryKey> keys) {
    List<TaskExecutor> executors = new ArrayList<>();
    for (ProfileTaskQueryKey key : keys) {
      TaskExecutor executor = taskExecutorMap.remove(key);
      if (executor != null) {
        executor.requestStop();
        executors.add(executor);
      }
    }
    for (TaskExecutor executor : executors) {
      try {
        executor.stop();
      } catch (RuntimeException e) {
        log.error("Failed to stop task executor", e);
      }
    }
  }
}
