package ru.dimension.ui.collector;

import java.net.URISyntaxException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.dimension.db.metadata.DataType;
import ru.dimension.db.model.profile.SProfile;
import ru.dimension.db.model.profile.cstype.CSType;
import ru.dimension.db.model.profile.cstype.CType;
import ru.dimension.db.model.profile.cstype.SType;
import ru.dimension.ui.collector.collect.CollectorConstants;
import ru.dimension.ui.collector.collect.common.HttpProtocol;
import ru.dimension.ui.collector.collect.prometheus.ExporterParser;
import ru.dimension.ui.model.info.ConnectionInfo;
import ru.dimension.ui.model.parse.ParseType;
import ru.dimension.ui.security.EncryptDecrypt;

public interface HttpLoader {

  int MAX_HTTP_COLUMNS = 1000;

  static final Logger HTTP_LOADER_LOG = LogManager.getLogger(HttpLoader.class);

  default HttpProtocol getHttpProtocol(ConnectionInfo connectionInfo,
                                       EncryptDecrypt encryptDecrypt) {
    HttpProtocol httpProtocol = new HttpProtocol();
    try {
      httpProtocol.parseUrl(connectionInfo.getUrl());
      httpProtocol.setMethod(connectionInfo.getHttpMethod() != null ? connectionInfo.getHttpMethod().name() : "GET");
      httpProtocol.setAuthorization(buildAuthorization(connectionInfo, encryptDecrypt));
      ParseType parseType = connectionInfo.getParseType();
      if (parseType == null) {
        throw new IllegalStateException("parseType is not configured");
      }
      httpProtocol.setParseType(
          ParseType.PROMETHEUS.equals(parseType) ? CollectorConstants.PARSE_PROMETHEUS :
          CollectorConstants.PARSE_JSON_PATH);
      httpProtocol.setSuccessCodes(List.of("200"));
    } catch (URISyntaxException e) {
      throw new IllegalStateException("Failed to parse http url: " + connectionInfo.getUrl(), e);
    }

    return httpProtocol;
  }

  private static HttpProtocol.Authorization buildAuthorization(ConnectionInfo connectionInfo,
                                                               EncryptDecrypt encryptDecrypt) {
    if (connectionInfo == null || connectionInfo.getUserName() == null || connectionInfo.getUserName().isEmpty()) {
      return null;
    }
    String password = connectionInfo.getPassword();
    if (password != null && !password.isEmpty()) {
      password = Objects.requireNonNull(encryptDecrypt).decrypt(password);
    }
    return HttpProtocol.Authorization.builder()
        .type(CollectorConstants.BASIC_AUTH)
        .basicAuthUsername(connectionInfo.getUserName())
        .basicAuthPassword(password)
        .build();
  }

  default void fillSProfileFromResponse(ExporterParser parser,
                                        String response,
                                        ParseType parseType,
                                        SProfile sProfile) {
    if (response == null || response.isBlank()) {
      throw new IllegalStateException("Empty response for metadata building");
    }

    if (!ParseType.PROMETHEUS.equals(parseType)) {
      throw new IllegalStateException("Only Prometheus parsing is supported for metadata building, got: " + parseType);
    }

    Map<String, CSType> csTypeMap = new LinkedHashMap<>();

    csTypeMap.put("ID", CSType.builder().isTimeStamp(true).sType(SType.RAW).cType(CType.LONG).dType(DataType.LONG)
        .build());

    Map<String, List<Entry<String, Double>>> metricKeyValue = parser.textToMetricKeyValue(response);

    if (metricKeyValue.isEmpty()) {
      throw new IllegalStateException("No metrics found in response");
    }

    int columnCount = csTypeMap.size();
    for (List<Entry<String, Double>> metricFamily : metricKeyValue.values()) {
      for (Entry<String, Double> metric : metricFamily) {
        if (csTypeMap.containsKey(metric.getKey())) {
          continue;
        }
        if (columnCount >= MAX_HTTP_COLUMNS) {
          HTTP_LOADER_LOG.warn("HTTP metadata: exceeded {} columns, ignoring remaining series", MAX_HTTP_COLUMNS);
          break;
        }
        csTypeMap.put(metric.getKey(), CSType.builder().isTimeStamp(false)
            .sType(SType.RAW)
            .cType(CType.DOUBLE)
            .dType(DataType.DOUBLE).build());
        columnCount++;
      }
      if (columnCount >= MAX_HTTP_COLUMNS) {
        break;
      }
    }

    sProfile.setCsTypeMap(csTypeMap);
  }
}
