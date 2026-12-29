package ru.dimension.ui.collector.collect.os;

import java.util.Map;

public interface OsMetricsSource {

  Map<String, Object> sample(long timestamp) throws Exception;

  int processorCount();

  void close();

  default boolean isWarmUp() {
    return false;
  }
}
