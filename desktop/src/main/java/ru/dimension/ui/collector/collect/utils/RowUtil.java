package ru.dimension.ui.collector.collect.utils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.db.metadata.DataType;
import ru.dimension.db.model.profile.cstype.CType;

public final class RowUtil {

  private RowUtil() {
  }

  public static List<List<Object>> toRow(Map<String, Object> values,
                                         List<CProfile> cProfiles) {
    List<List<Object>> data = new ArrayList<>(cProfiles.size());
    for (CProfile cProfile : cProfiles) {
      Object value = values.get(cProfile.getColName());
      data.add(addValue(value != null ? value : defaultValueFor(cProfile)));
    }
    return data;
  }

  public static Object defaultValueFor(CProfile cProfile) {
    DataType dType = cProfile.getCsType().getDType();

    if (DataType.MAP.equals(dType)) {
      return new LinkedHashMap<>();
    }
    if (DataType.ARRAY.equals(dType)) {
      return new String[0];
    }

    return switch (cProfile.getCsType().getCType()) {
      case LONG -> 0L;
      case DOUBLE -> 0d;
      case INT -> 0;
      case BYTE -> (byte) 0;
      case FLOAT -> 0f;
      case STRING -> "";
      default -> 0L;
    };
  }

  public static ArrayList<Object> addValue(Object value) {
    ArrayList<Object> list = new ArrayList<>(1);
    list.add(value);
    return list;
  }
}
