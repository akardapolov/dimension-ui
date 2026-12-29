package ru.dimension.ui.collector.collect.os;

import static ru.dimension.ui.collector.OsLoader.COLUMN_CPU_LOAD;
import static ru.dimension.ui.collector.OsLoader.COLUMN_MEM_AVAILABLE;
import static ru.dimension.ui.collector.OsLoader.COLUMN_MEM_TOTAL;
import static ru.dimension.ui.collector.OsLoader.COLUMN_MEM_USED;
import static ru.dimension.ui.collector.OsLoader.COLUMN_PROCESS_COUNT;
import static ru.dimension.ui.collector.OsLoader.COLUMN_PROC_CPU_MAP;
import static ru.dimension.ui.collector.OsLoader.COLUMN_PROC_MEM_MAP;
import static ru.dimension.ui.collector.OsLoader.COLUMN_SWAP_TOTAL;
import static ru.dimension.ui.collector.OsLoader.COLUMN_SWAP_USED;
import static ru.dimension.ui.collector.OsLoader.COLUMN_TIMESTAMP;
import static ru.dimension.ui.collector.OsLoader.TOP_PROCESS_LIMIT;
import static ru.dimension.ui.collector.OsLoader.cpuCoreColumn;
import static ru.dimension.ui.collector.OsLoader.topCpuNameColumn;
import static ru.dimension.ui.collector.OsLoader.topCpuValueColumn;
import static ru.dimension.ui.collector.OsLoader.topMemNameColumn;
import static ru.dimension.ui.collector.OsLoader.topMemValueColumn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.hardware.VirtualMemory;
import oshi.software.os.OSProcess;
import oshi.software.os.OperatingSystem;

public class LocalOsMetricsSource implements OsMetricsSource {

  private static final int IDLE_PROCESS_PID = 0;

  private static final class SystemInfoHolder {
    static final SystemInfo SYSTEM_INFO = new SystemInfo();
  }

  private final SystemInfo systemInfo = SystemInfoHolder.SYSTEM_INFO;
  private final HardwareAbstractionLayer hardware = systemInfo.getHardware();
  private final OperatingSystem operatingSystem = systemInfo.getOperatingSystem();
  private final CentralProcessor processor = hardware.getProcessor();
  private final int logicalCpuCount = Math.max(1, processor.getLogicalProcessorCount());
  private final OsProcessAggregator processAggregator = new OsProcessAggregator();
  private final String timestampColumn;

  public LocalOsMetricsSource(String timestampColumn) {
    this.timestampColumn = timestampColumn;
  }

  public static SystemInfo getSystemInfo() {
    return SystemInfoHolder.SYSTEM_INFO;
  }

  public static int localProcessorCount() {
    return Math.max(1, getSystemInfo().getHardware().getProcessor().getLogicalProcessorCount());
  }

  private long[] previousSystemTicks;
  private long[][] previousProcessorTicks;
  private Map<Integer, OSProcess> previousProcesses = Map.of();

  @Override
  public Map<String, Object> sample(long timestamp) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put(timestampColumn, timestamp);

    boolean warmingUp = previousSystemTicks == null;

    long[] systemTicks = processor.getSystemCpuLoadTicks();
    long[][] processorTicks = processor.getProcessorCpuLoadTicks();

    values.put(COLUMN_CPU_LOAD, warmingUp
        ? 0d
        : processor.getSystemCpuLoadBetweenTicks(previousSystemTicks) * 100d);

    double[] coreLoads = warmingUp
        ? new double[logicalCpuCount]
        : processor.getProcessorCpuLoadBetweenTicks(previousProcessorTicks);
    for (int i = 0; i < coreLoads.length; i++) {
      values.put(cpuCoreColumn(i + 1), coreLoads[i] * 100d);
    }

    GlobalMemory memory = hardware.getMemory();
    VirtualMemory virtualMemory = memory.getVirtualMemory();
    long memTotal = memory.getTotal();
    long memAvailable = memory.getAvailable();

    values.put(COLUMN_MEM_TOTAL, memTotal);
    values.put(COLUMN_MEM_AVAILABLE, memAvailable);
    values.put(COLUMN_MEM_USED, memTotal - memAvailable);
    values.put(COLUMN_SWAP_TOTAL, virtualMemory.getSwapTotal());
    values.put(COLUMN_SWAP_USED, virtualMemory.getSwapUsed());
    values.put(COLUMN_PROCESS_COUNT, (long) operatingSystem.getProcessCount());

    List<OSProcess> processes = operatingSystem.getProcesses(null, null, 0).stream()
        .filter(p -> p != null && p.getProcessID() != IDLE_PROCESS_PID)
        .toList();

    Map<Integer, OSProcess> currentProcesses = new HashMap<>(processes.size() * 2);
    PriorityQueue<ProcessCpu> topCpu = new PriorityQueue<>(TOP_PROCESS_LIMIT,
        Comparator.comparingDouble(ProcessCpu::cpuLoad));
    PriorityQueue<OSProcess> topMem = new PriorityQueue<>(TOP_PROCESS_LIMIT,
        Comparator.comparingLong(OSProcess::getResidentSetSize));
    List<OsProcessAggregator.ProcessSample> samples = new ArrayList<>(processes.size());

    for (OSProcess process : processes) {
      currentProcesses.put(process.getProcessID(), process);

      Double cpuPercent = null;
      if (!warmingUp) {
        OSProcess previous = previousProcesses.get(process.getProcessID());
        if (previous != null) {
          double load = process.getProcessCpuLoadBetweenTicks(previous) / logicalCpuCount;
          load = Math.max(0d, Math.min(1d, load));

          if (topCpu.size() < TOP_PROCESS_LIMIT) {
            topCpu.offer(new ProcessCpu(process.getName(), load));
          } else if (load > topCpu.peek().cpuLoad()) {
            topCpu.poll();
            topCpu.offer(new ProcessCpu(process.getName(), load));
          }
          cpuPercent = load * 100d;
        }
      }

      if (topMem.size() < TOP_PROCESS_LIMIT) {
        topMem.offer(process);
      } else if (process.getResidentSetSize() > topMem.peek().getResidentSetSize()) {
        topMem.poll();
        topMem.offer(process);
      }

      samples.add(new OsProcessAggregator.ProcessSample(
          process.getProcessID(), process.getName(), cpuPercent, process.getResidentSetSize()));
    }

    List<ProcessCpu> cpuRanked = topCpu.stream()
        .sorted(Comparator.comparingDouble(ProcessCpu::cpuLoad).reversed())
        .toList();

    for (int i = 0; i < TOP_PROCESS_LIMIT; i++) {
      ProcessCpu entry = i < cpuRanked.size() ? cpuRanked.get(i) : ProcessCpu.EMPTY;
      values.put(topCpuNameColumn(i + 1), entry.name());
      values.put(topCpuValueColumn(i + 1), entry.cpuLoad() * 100d);
    }

    List<OSProcess> memRanked = topMem.stream()
        .sorted(Comparator.comparingLong(OSProcess::getResidentSetSize).reversed())
        .toList();

    for (int i = 0; i < TOP_PROCESS_LIMIT; i++) {
      OSProcess entry = i < memRanked.size() ? memRanked.get(i) : null;
      values.put(topMemNameColumn(i + 1), entry != null ? entry.getName() : "");
      values.put(topMemValueColumn(i + 1), entry != null ? entry.getResidentSetSize() : 0L);
    }

    OsProcessAggregator.ProcessMaps processMaps = processAggregator.aggregate(samples);
    values.put(COLUMN_PROC_CPU_MAP, processMaps.cpuMap());
    values.put(COLUMN_PROC_MEM_MAP, processMaps.memMap());

    previousSystemTicks = systemTicks;
    previousProcessorTicks = processorTicks;
    previousProcesses = currentProcesses;

    return values;
  }

  @Override
  public int processorCount() {
    return logicalCpuCount;
  }

  @Override
  public void close() {
  }

  @Override
  public boolean isWarmUp() {
    return previousSystemTicks == null;
  }

  private record ProcessCpu(String name, double cpuLoad) {

    private static final ProcessCpu EMPTY = new ProcessCpu("", 0d);
  }
}