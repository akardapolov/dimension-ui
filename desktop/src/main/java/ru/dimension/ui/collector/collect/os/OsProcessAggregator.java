package ru.dimension.ui.collector.collect.os;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class OsProcessAggregator {

  public static final double CPU_THRESHOLD_PERCENT = 0.1d;
  public static final long MEMORY_THRESHOLD_BYTES = 10L * 1024L * 1024L;
  public static final int MAX_PROCESS_KEYS = 100;
  public static final long CPU_SCALE = 100L;
  public static final long BYTES_PER_MB = 1024L * 1024L;
  public static final String UNKNOWN_PROCESS = "unknown";
  public static final int MAX_KEY_LENGTH = 128;

  private static final int IDLE_PROCESS_PID = 0;
  private static final Pattern KEY_SEPARATORS_PATTERN = Pattern.compile("[=,{}\r\n]");

  public record ProcessSample(int pid, String name, Double cpuPercent, long rssBytes) {
  }

  public record ProcessMaps(Map<String, Long> cpuMap, Map<String, Long> memMap) {
  }

  public ProcessMaps aggregate(List<ProcessSample> samples) {
    Map<String, Double> cpuSums = new LinkedHashMap<>();
    Map<String, Long> memSums = new LinkedHashMap<>();

    for (ProcessSample sample : samples) {
      if (sample.pid() == IDLE_PROCESS_PID) {
        continue;
      }

      String key = normalizeName(sample.name());

      if (sample.cpuPercent() != null) {
        cpuSums.merge(key, clampPercent(sample.cpuPercent()), Double::sum);
      }
      if (sample.rssBytes() > 0) {
        memSums.merge(key, sample.rssBytes(), Long::sum);
      }
    }

    Map<String, Long> cpuMap = new LinkedHashMap<>();
    for (Map.Entry<String, Double> entry : cpuSums.entrySet()) {
      double percent = clampPercent(entry.getValue());
      if (percent >= CPU_THRESHOLD_PERCENT) {
        cpuMap.put(entry.getKey(), Math.round(percent * CPU_SCALE));
      }
    }

    Map<String, Long> memMap = new LinkedHashMap<>();
    for (Map.Entry<String, Long> entry : memSums.entrySet()) {
      if (entry.getValue() >= MEMORY_THRESHOLD_BYTES) {
        memMap.put(entry.getKey(), entry.getValue() / BYTES_PER_MB);
      }
    }

    return new ProcessMaps(limitTop(cpuMap), limitTop(memMap));
  }

  private Map<String, Long> limitTop(Map<String, Long> values) {
    List<Map.Entry<String, Long>> entries = new ArrayList<>(values.entrySet());
    entries.sort(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                     .thenComparing(Map.Entry.comparingByKey()));

    Map<String, Long> result = new LinkedHashMap<>();
    for (Map.Entry<String, Long> entry : entries) {
      if (result.size() >= MAX_PROCESS_KEYS) {
        break;
      }
      result.put(entry.getKey(), entry.getValue());
    }
    return result;
  }

  private double clampPercent(double percent) {
    return Math.max(0d, Math.min(100d, percent));
  }

  private String normalizeName(String name) {
    String trimmed = name == null ? "" : name.trim();
    if (trimmed.isEmpty()) {
      return UNKNOWN_PROCESS;
    }

    String sanitized = KEY_SEPARATORS_PATTERN.matcher(trimmed).replaceAll("_");
    return sanitized.length() > MAX_KEY_LENGTH ? sanitized.substring(0, MAX_KEY_LENGTH) : sanitized;
  }
}
