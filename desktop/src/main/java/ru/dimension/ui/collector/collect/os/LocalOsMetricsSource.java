package ru.dimension.ui.collector.collect.os;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.hardware.VirtualMemory;
import oshi.software.os.OSProcess;
import oshi.software.os.OperatingSystem;

import static ru.dimension.ui.collector.OsLoader.COLUMN_CPU_LOAD;
import static ru.dimension.ui.collector.OsLoader.COLUMN_MEM_AVAILABLE;
import static ru.dimension.ui.collector.OsLoader.COLUMN_MEM_TOTAL;
import static ru.dimension.ui.collector.OsLoader.COLUMN_MEM_USED;
import static ru.dimension.ui.collector.OsLoader.COLUMN_PROCESS_COUNT;
import static ru.dimension.ui.collector.OsLoader.COLUMN_SWAP_TOTAL;
import static ru.dimension.ui.collector.OsLoader.COLUMN_SWAP_USED;
import static ru.dimension.ui.collector.OsLoader.COLUMN_TIMESTAMP;
import static ru.dimension.ui.collector.OsLoader.TOP_PROCESS_LIMIT;
import static ru.dimension.ui.collector.OsLoader.cpuCoreColumn;
import static ru.dimension.ui.collector.OsLoader.topCpuNameColumn;
import static ru.dimension.ui.collector.OsLoader.topCpuValueColumn;
import static ru.dimension.ui.collector.OsLoader.topMemNameColumn;
import static ru.dimension.ui.collector.OsLoader.topMemValueColumn;

public class LocalOsMetricsSource implements OsMetricsSource {

  private final SystemInfo systemInfo = new SystemInfo();
  private final HardwareAbstractionLayer hardware = systemInfo.getHardware();
  private final OperatingSystem operatingSystem = systemInfo.getOperatingSystem();
  private final CentralProcessor processor = hardware.getProcessor();

  private long[] previousSystemTicks;
  private long[][] previousProcessorTicks;
  private Map<Integer, OSProcess> previousProcesses = Map.of();

  @Override
  public Map<String, Object> sample(long timestamp) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put(COLUMN_TIMESTAMP, timestamp);

    boolean warmingUp = previousSystemTicks == null;
    long[] systemTicks = processor.getSystemCpuLoadTicks();
    long[][] processorTicks = processor.getProcessorCpuLoadTicks();

    values.put(COLUMN_CPU_LOAD, warmingUp
        ? 0d
        : processor.getSystemCpuLoadBetweenTicks(previousSystemTicks) * 100d);

    double[] coreLoads = warmingUp
        ? new double[processor.getLogicalProcessorCount()]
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

    List<OSProcess> processes = operatingSystem.getProcesses(null, null, 0);
    Map<Integer, OSProcess> currentProcesses = new HashMap<>(processes.size() * 2);
    List<ProcessCpu> cpuRanked = new ArrayList<>(processes.size());

    for (OSProcess process : processes) {
      if (process == null) {
        continue;
      }
      OSProcess previous = previousProcesses.get(process.getProcessID());
      double cpuLoad = warmingUp
          ? process.getProcessCpuLoadCumulative()
          : process.getProcessCpuLoadBetweenTicks(previous);
      cpuRanked.add(new ProcessCpu(process.getName(), cpuLoad));
      currentProcesses.put(process.getProcessID(), process);
    }

    cpuRanked.sort(Comparator.comparingDouble(ProcessCpu::cpuLoad).reversed());
    for (int i = 0; i < TOP_PROCESS_LIMIT; i++) {
      ProcessCpu entry = i < cpuRanked.size() ? cpuRanked.get(i) : ProcessCpu.EMPTY;
      values.put(topCpuNameColumn(i + 1), entry.name());
      values.put(topCpuValueColumn(i + 1), entry.cpuLoad() * 100d);
    }

    List<OSProcess> memRanked = new ArrayList<>();
    for (OSProcess process : processes) {
      if (process != null) {
        memRanked.add(process);
      }
    }
    memRanked.sort(Comparator.comparingLong(OSProcess::getResidentSetSize).reversed());
    for (int i = 0; i < TOP_PROCESS_LIMIT; i++) {
      OSProcess entry = i < memRanked.size() ? memRanked.get(i) : null;
      values.put(topMemNameColumn(i + 1), entry != null ? entry.getName() : "");
      values.put(topMemValueColumn(i + 1), entry != null ? entry.getResidentSetSize() : 0L);
    }

    previousSystemTicks = systemTicks;
    previousProcessorTicks = processorTicks;
    previousProcesses = currentProcesses;

    return values;
  }

  @Override
  public int processorCount() {
    return processor.getLogicalProcessorCount();
  }

  @Override
  public void close() {
  }

  private record ProcessCpu(String name, double cpuLoad) {
    private static final ProcessCpu EMPTY = new ProcessCpu("", 0d);
  }
}
