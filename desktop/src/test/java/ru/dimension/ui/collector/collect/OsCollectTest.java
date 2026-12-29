package ru.dimension.ui.collector.collect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.dimension.db.metadata.DataType;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.model.profile.cstype.CSType;
import ru.dimension.db.model.profile.cstype.CType;
import ru.dimension.db.model.profile.cstype.SType;
import ru.dimension.ui.collector.collect.utils.RowUtil;

class OsCollectTest {

  @Test
  void defaultValueForMapIsEmptyMap() {
    Object value = RowUtil.defaultValueFor(profile(DataType.MAP, CType.STRING));

    assertInstanceOf(Map.class, value);
    assertTrue(((Map<?, ?>) value).isEmpty());
  }

  @Test
  void defaultValueForArrayIsEmptyArray() {
    Object value = RowUtil.defaultValueFor(profile(DataType.ARRAY, CType.STRING));

    assertInstanceOf(String[].class, value);
    assertEquals(0, ((String[]) value).length);
  }

  @Test
  void defaultValueForStringIsEmptyString() {
    assertEquals("", RowUtil.defaultValueFor(profile(DataType.VARCHAR, CType.STRING)));
  }

  @Test
  void defaultValueForNumericIsZero() {
    assertEquals(0L, RowUtil.defaultValueFor(profile(DataType.LONG, CType.LONG)));
    assertEquals(0.0d, RowUtil.defaultValueFor(profile(DataType.DOUBLE, CType.DOUBLE)));
  }

  @Test
  void toRowUsesDefaultsForMissingColumns() {
    CProfile timestamp = profile("ID", DataType.LONG, CType.LONG);
    CProfile cpuMap = profile("procCpuMap", DataType.MAP, CType.STRING);
    CProfile message = profile("message", DataType.VARCHAR, CType.STRING);

    Map<String, Object> values = new LinkedHashMap<>();
    values.put("ID", 123L);

    List<List<Object>> row = RowUtil.toRow(values, List.of(timestamp, cpuMap, message));

    assertEquals(3, row.size());
    assertEquals(List.of(123L), row.get(0));
    assertEquals(1, row.get(1).size());
    assertInstanceOf(Map.class, row.get(1).get(0));
    assertTrue(((Map<?, ?>) row.get(1).get(0)).isEmpty());
    assertEquals(List.of(""), row.get(2));
  }

  @Test
  void toRowPassesExistingMapValue() {
    CProfile cpuMap = profile("procCpuMap", DataType.MAP, CType.STRING);

    Map<String, Long> map = new LinkedHashMap<>();
    map.put("chrome.exe", 1250L);

    Map<String, Object> values = new LinkedHashMap<>();
    values.put("procCpuMap", map);

    List<List<Object>> row = RowUtil.toRow(values, List.of(cpuMap));

    assertEquals(List.of(map), row.get(0));
  }

  private CProfile profile(DataType dType,
                           CType cType) {
    return profile("column", dType, cType);
  }

  private CProfile profile(String name,
                           DataType dType,
                           CType cType) {
    return CProfile.builder()
        .colName(name)
        .csType(CSType.builder()
                    .sType(SType.RAW)
                    .cType(cType)
                    .dType(dType)
                    .build())
        .build();
  }
}
