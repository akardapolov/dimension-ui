package ru.dimension.ui.collector.collect.os;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.dimension.ui.collector.collect.os.OsProcessAggregator.ProcessMaps;
import ru.dimension.ui.collector.collect.os.OsProcessAggregator.ProcessSample;

class OsProcessAggregatorTest {

  private static final long MB = OsProcessAggregator.BYTES_PER_MB;

  private final OsProcessAggregator aggregator = new OsProcessAggregator();

  @Test
  void aggregatesProcessesWithSameName() {
    ProcessMaps maps = aggregator.aggregate(List.of(
        new ProcessSample(1, "chrome", 1.5d, 100 * MB),
        new ProcessSample(2, "chrome", 2.5d, 200 * MB),
        new ProcessSample(3, "firefox", 0.5d, 50 * MB)
    ));

    assertEquals(400L, maps.cpuMap().get("chrome"));
    assertEquals(50L, maps.cpuMap().get("firefox"));
    assertEquals(300L, maps.memMap().get("chrome"));
    assertEquals(50L, maps.memMap().get("firefox"));
  }

  @Test
  void excludesIdleProcess() {
    ProcessMaps maps = aggregator.aggregate(List.of(
        new ProcessSample(0, "System Idle Process", 100d, 1000 * MB),
        new ProcessSample(1, "chrome", 1d, 20 * MB)
    ));

    assertEquals(1, maps.cpuMap().size());
    assertEquals(1, maps.memMap().size());
    assertFalse(maps.cpuMap().containsKey("System Idle Process"));
    assertFalse(maps.memMap().containsKey("System Idle Process"));
  }

  @Test
  void appliesThresholds() {
    ProcessMaps belowThreshold = aggregator.aggregate(List.of(
        new ProcessSample(1, "tiny", 0.09d, 10 * MB - 1)
    ));

    assertTrue(belowThreshold.cpuMap().isEmpty());
    assertTrue(belowThreshold.memMap().isEmpty());

    ProcessMaps atThreshold = aggregator.aggregate(List.of(
        new ProcessSample(1, "edge", 0.1d, 10 * MB)
    ));

    assertEquals(10L, atThreshold.cpuMap().get("edge"));
    assertEquals(10L, atThreshold.memMap().get("edge"));
  }

  @Test
  void appliesThresholdAfterAggregation() {
    ProcessMaps maps = aggregator.aggregate(List.of(
        new ProcessSample(1, "chrome", null, 6 * MB),
        new ProcessSample(2, "chrome", null, 7 * MB)
    ));

    assertEquals(13L, maps.memMap().get("chrome"));
  }

  @Test
  void limitsKeys() {
    List<ProcessSample> samples = new ArrayList<>();
    for (int i = 1; i <= 105; i++) {
      samples.add(new ProcessSample(i, "p" + i, 1d + i * 0.01d, 20 * MB));
    }

    ProcessMaps maps = aggregator.aggregate(samples);

    assertEquals(OsProcessAggregator.MAX_PROCESS_KEYS, maps.cpuMap().size());
    assertEquals(OsProcessAggregator.MAX_PROCESS_KEYS, maps.memMap().size());
    assertTrue(maps.cpuMap().containsKey("p105"));
    assertFalse(maps.cpuMap().containsKey("p1"));
  }

  @Test
  void warmUpCollectsMemoryOnly() {
    ProcessMaps maps = aggregator.aggregate(List.of(
        new ProcessSample(1, "chrome", null, 50 * MB),
        new ProcessSample(2, "firefox", null, 40 * MB)
    ));

    assertTrue(maps.cpuMap().isEmpty());
    assertEquals(50L, maps.memMap().get("chrome"));
    assertEquals(40L, maps.memMap().get("firefox"));
  }

  @Test
  void newProcessExcludedFromCpuMap() {
    ProcessMaps maps = aggregator.aggregate(List.of(
        new ProcessSample(1, "chrome", null, 50 * MB),
        new ProcessSample(2, "chrome", 2d, 60 * MB)
    ));

    assertEquals(200L, maps.cpuMap().get("chrome"));
    assertEquals(1, maps.cpuMap().size());
    assertEquals(110L, maps.memMap().get("chrome"));
  }

  @Test
  void encodesCpuInHundredthsOfPercent() {
    ProcessMaps maps = aggregator.aggregate(List.of(
        new ProcessSample(1, "chrome", 12.5d, 20 * MB)
    ));

    assertEquals(1250L, maps.cpuMap().get("chrome"));
  }

  @Test
  void clampsCpuValues() {
    ProcessMaps maps = aggregator.aggregate(List.of(
        new ProcessSample(1, "hot", 150d, 20 * MB),
        new ProcessSample(2, "negative", -5d, 20 * MB)
    ));

    assertEquals(10000L, maps.cpuMap().get("hot"));
    assertFalse(maps.cpuMap().containsKey("negative"));
  }

  @Test
  void normalizesKeys() {
    ProcessMaps maps = aggregator.aggregate(List.of(
        new ProcessSample(1, null, 1d, 20 * MB),
        new ProcessSample(2, "   ", 2d, 20 * MB),
        new ProcessSample(3, "a=b,c{d}e", 3d, 20 * MB),
        new ProcessSample(4, "chrome.exe", 4d, 20 * MB)
    ));

    assertEquals(300L, maps.cpuMap().get(OsProcessAggregator.UNKNOWN_PROCESS));
    assertEquals(300L, maps.cpuMap().get("a_b_c_d_e"));
    assertEquals(400L, maps.cpuMap().get("chrome.exe"));
    assertFalse(maps.cpuMap().containsKey(null));
  }

  @Test
  void returnsMapsOrderedByValueDescending() {
    ProcessMaps maps = aggregator.aggregate(List.of(
        new ProcessSample(1, "small", 1d, 20 * MB),
        new ProcessSample(2, "large", 5d, 40 * MB),
        new ProcessSample(3, "medium", 3d, 30 * MB)
    ));

    assertEquals(List.of("large", "medium", "small"), new ArrayList<>(maps.cpuMap().keySet()));
    assertEquals(List.of("large", "medium", "small"), new ArrayList<>(maps.memMap().keySet()));
  }
}
