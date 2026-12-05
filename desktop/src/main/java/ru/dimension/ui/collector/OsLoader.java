package ru.dimension.ui.collector;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oshi.SystemInfo;
import ru.dimension.db.metadata.DataType;
import ru.dimension.db.model.profile.SProfile;
import ru.dimension.db.model.profile.cstype.CSType;
import ru.dimension.db.model.profile.cstype.CType;
import ru.dimension.db.model.profile.cstype.SType;
import ru.dimension.ui.collector.collect.common.OsProtocol;
import ru.dimension.ui.model.info.ConnectionInfo;
import ru.dimension.ui.security.EncryptDecrypt;

public interface OsLoader {

  String COLUMN_TIMESTAMP = "ID";

  String COLUMN_CPU_LOAD = "cpuLoad";
  String COLUMN_CPU_CORE_PREFIX = "cpuCore";
  String COLUMN_MEM_USED = "memUsed";
  String COLUMN_MEM_AVAILABLE = "memAvailable";
  String COLUMN_MEM_TOTAL = "memTotal";
  String COLUMN_SWAP_USED = "swapUsed";
  String COLUMN_SWAP_TOTAL = "swapTotal";
  String COLUMN_PROCESS_COUNT = "procCount";
  String COLUMN_TOP_CPU_PROCESS_PREFIX = "topCpuProc";
  String COLUMN_TOP_MEM_PROCESS_PREFIX = "topMemProc";
  String COLUMN_NAME_SUFFIX = "Name";
  String COLUMN_CPU_SUFFIX = "Cpu";
  String COLUMN_MEM_SUFFIX = "Mem";

  int TOP_PROCESS_LIMIT = 5;
  int DEFAULT_SSH_PORT = 22;

  static String cpuCoreColumn(int index) {
    return COLUMN_CPU_CORE_PREFIX + index;
  }

  static String topCpuNameColumn(int slot) {
    return COLUMN_TOP_CPU_PROCESS_PREFIX + slot + COLUMN_NAME_SUFFIX;
  }

  static String topCpuValueColumn(int slot) {
    return COLUMN_TOP_CPU_PROCESS_PREFIX + slot + COLUMN_CPU_SUFFIX;
  }

  static String topMemNameColumn(int slot) {
    return COLUMN_TOP_MEM_PROCESS_PREFIX + slot + COLUMN_NAME_SUFFIX;
  }

  static String topMemValueColumn(int slot) {
    return COLUMN_TOP_MEM_PROCESS_PREFIX + slot + COLUMN_MEM_SUFFIX;
  }

  static int localProcessorCount() {
    return new SystemInfo().getHardware().getProcessor().getLogicalProcessorCount();
  }

  default List<String> osColumnNames(int processorCount) {
    List<String> columns = new ArrayList<>();
    columns.add(COLUMN_TIMESTAMP);
    columns.add(COLUMN_CPU_LOAD);
    for (int i = 1; i <= processorCount; i++) {
      columns.add(cpuCoreColumn(i));
    }
    columns.add(COLUMN_MEM_USED);
    columns.add(COLUMN_MEM_AVAILABLE);
    columns.add(COLUMN_MEM_TOTAL);
    columns.add(COLUMN_SWAP_USED);
    columns.add(COLUMN_SWAP_TOTAL);
    columns.add(COLUMN_PROCESS_COUNT);
    for (int i = 1; i <= TOP_PROCESS_LIMIT; i++) {
      columns.add(topCpuNameColumn(i));
      columns.add(topCpuValueColumn(i));
      columns.add(topMemNameColumn(i));
      columns.add(topMemValueColumn(i));
    }
    return columns;
  }

  default OsProtocol getOsProtocol(ConnectionInfo connectionInfo,
                                   EncryptDecrypt encryptDecrypt) {
    String url = connectionInfo.getUrl() == null ? "" : connectionInfo.getUrl().trim();

    if (url.isEmpty()) {
      return OsProtocol.builder()
          .local(true)
          .port(DEFAULT_SSH_PORT)
          .build();
    }

    String password = connectionInfo.getPassword();
    if (password != null && !password.isEmpty() && encryptDecrypt != null) {
      password = encryptDecrypt.decrypt(password);
    }

    int portIndex = url.lastIndexOf(':');
    String host = url;
    int port = DEFAULT_SSH_PORT;
    if (portIndex > 0 && portIndex < url.length() - 1) {
      host = url.substring(0, portIndex);
      port = Integer.parseInt(url.substring(portIndex + 1));
    }

    return OsProtocol.builder()
        .local(false)
        .host(host)
        .port(port)
        .username(connectionInfo.getUserName())
        .password(password)
        .build();
  }

  default void fillSProfileOs(SProfile sProfile,
                              int processorCount) {
    Map<String, CSType> csTypeMap = new LinkedHashMap<>();

    csTypeMap.put(COLUMN_TIMESTAMP, CSType.builder()
        .isTimeStamp(true)
        .sType(SType.RAW)
        .cType(CType.LONG)
        .dType(DataType.LONG)
        .build());
    csTypeMap.put(COLUMN_CPU_LOAD, doubleType());
    for (int i = 1; i <= processorCount; i++) {
      csTypeMap.put(cpuCoreColumn(i), doubleType());
    }
    csTypeMap.put(COLUMN_MEM_USED, longType());
    csTypeMap.put(COLUMN_MEM_AVAILABLE, longType());
    csTypeMap.put(COLUMN_MEM_TOTAL, longType());
    csTypeMap.put(COLUMN_SWAP_USED, longType());
    csTypeMap.put(COLUMN_SWAP_TOTAL, longType());
    csTypeMap.put(COLUMN_PROCESS_COUNT, longType());
    for (int i = 1; i <= TOP_PROCESS_LIMIT; i++) {
      csTypeMap.put(topCpuNameColumn(i), stringType());
      csTypeMap.put(topCpuValueColumn(i), doubleType());
      csTypeMap.put(topMemNameColumn(i), stringType());
      csTypeMap.put(topMemValueColumn(i), longType());
    }

    sProfile.setCsTypeMap(csTypeMap);
  }

  private static CSType stringType() {
    return CSType.builder()
        .isTimeStamp(false)
        .sType(SType.RAW)
        .cType(CType.STRING)
        .dType(DataType.STRING)
        .build();
  }

  private static CSType doubleType() {
    return CSType.builder()
        .isTimeStamp(false)
        .sType(SType.RAW)
        .cType(CType.DOUBLE)
        .dType(DataType.DOUBLE)
        .build();
  }

  private static CSType longType() {
    return CSType.builder()
        .isTimeStamp(false)
        .sType(SType.RAW)
        .cType(CType.LONG)
        .dType(DataType.LONG)
        .build();
  }
}
