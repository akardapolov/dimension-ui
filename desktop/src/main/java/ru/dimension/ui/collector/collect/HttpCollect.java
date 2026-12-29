package ru.dimension.ui.collector.collect;

import static ru.dimension.ui.collector.collect.CollectorConstants.PARSE_PROMETHEUS;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.core.DStore;
import ru.dimension.db.exception.EnumByteExceedException;
import ru.dimension.db.exception.SqlColMetadataException;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.collector.HttpLoader;
import ru.dimension.ui.collector.collect.common.HttpProtocol;
import ru.dimension.ui.collector.collect.prometheus.ExporterParser;
import ru.dimension.ui.collector.collect.utils.CommonUtil;
import ru.dimension.ui.collector.collect.utils.RowUtil;
import ru.dimension.ui.collector.http.HttpResponseFetcher;
import ru.dimension.ui.model.ProfileTaskQueryKey;
import ru.dimension.ui.model.info.ConnectionInfo;
import ru.dimension.ui.model.info.QueryInfo;
import ru.dimension.ui.model.info.TableInfo;
import ru.dimension.ui.model.info.TaskInfo;
import ru.dimension.ui.security.EncryptDecrypt;
import ru.dimension.ui.state.SqlQueryState;


@Log4j2
public class HttpCollect extends AbstractCollect implements HttpLoader {

  private static final String ROOT_PATH = "/";

  private final HttpProtocol httpProtocol;

  private final ExporterParser parser;

  private final ProfileTaskQueryKey profileTaskQueryKey;

  private final TableInfo tableInfo;

  private final SqlQueryState sqlQueryState;

  private final HttpResponseFetcher httpResponseFetcher;

  private final DStore dStore;

  private int consecutiveErrors = 0;

  private int lastMissingCount = -1;

  public HttpCollect(ProfileTaskQueryKey profileTaskQueryKey,
                     TaskInfo taskInfo,
                     ConnectionInfo connectionInfo,
                     QueryInfo queryInfo,
                     TableInfo tableInfo,
                     SqlQueryState sqlQueryState,
                     HttpResponseFetcher httpResponseFetcher,
                     EncryptDecrypt encryptDecrypt,
                     ExporterParser exporterParser,
                     DStore dStore) {
    this.profileTaskQueryKey = profileTaskQueryKey;
    this.tableInfo = tableInfo;
    this.sqlQueryState = sqlQueryState;
    this.httpResponseFetcher = httpResponseFetcher;
    this.parser = exporterParser;
    this.dStore = dStore;

    this.httpProtocol = getHttpProtocol(connectionInfo, encryptDecrypt);
  }

  @Override
  public void collect() {
    long startTime = System.currentTimeMillis();

    try {
      validateParams(httpProtocol);
    } catch (Exception e) {
      logFailure("HTTP validate params failed", e);
      return;
    }

    String resp;
    try {
      resp = httpResponseFetcher.fetchResponse(httpProtocol);
    } catch (Exception e) {
      logFailure("HTTP fetch failed", e);
      return;
    }

    if (resp == null || resp.isEmpty()) {
      logFailure("HTTP response body is empty", null);
      return;
    }

    try {
      parseResponseByPrometheus(resp, startTime);
    } catch (Exception e) {
      logFailure("Parse error", e);
      return;
    }

    consecutiveErrors = 0;
    markCollectSuccess();
    sqlQueryState.setLastTimestamp(profileTaskQueryKey, startTime);
  }

  private void logFailure(String message, Exception e) {
    markCollectFailure(message + ": " + (e != null ? CommonUtil.getMessageFromThrowable(e) : "null"));
    if (consecutiveErrors == 0) {
      log.error("{}: {}", message, e != null ? CommonUtil.getMessageFromThrowable(e) : "null");
      if (e != null) {
        log.error("", e);
      }
    } else if (consecutiveErrors == 10) {
      log.warn("{}: {} (10 consecutive failures, suppressing stacktrace)", message, e != null ? CommonUtil.getMessageFromThrowable(e) : "null");
    }
    consecutiveErrors++;
  }

  private void validateParams(HttpProtocol httpProtocol) throws Exception {
    if (httpProtocol == null) {
      throw new Exception("Http/Https collect must has http params");
    }
    if (httpProtocol.getUrl() == null
        || httpProtocol.getUrl().isEmpty()
        || !httpProtocol.getUrl().startsWith(ROOT_PATH)) {
      httpProtocol.setUrl(httpProtocol.getUrl() == null ? ROOT_PATH : ROOT_PATH + httpProtocol.getUrl().trim());
    }

    if (httpProtocol.getSuccessCodes().isEmpty()) {
      httpProtocol.setSuccessCodes(List.of("200"));
    }

    if (!PARSE_PROMETHEUS.equals(httpProtocol.getParseType())) {
      throw new IllegalStateException("Unsupported parse type for HTTP collect: " + httpProtocol.getParseType());
    }
  }

  @Override
  public String getProtocol() {
    return CollectorConstants.PROTOCOL_HTTP;
  }

  private void parseResponseByPrometheus(String resp,
                                         long startTime)
      throws EnumByteExceedException, SqlColMetadataException {

    Map<String, List<Entry<String, Double>>> metricKeyValue = parser.textToMetricKeyValue(resp);

    Map<String, Double> metricValues = new LinkedHashMap<>();
    for (List<Entry<String, Double>> family : metricKeyValue.values()) {
      for (Entry<String, Double> entry : family) {
        metricValues.put(entry.getKey(), entry.getValue());
      }
    }

    List<List<Object>> data = new ArrayList<>(tableInfo.getCProfiles().size());
    int missingCount = 0;

    for (CProfile cProfile : tableInfo.getCProfiles()) {
      String colName = cProfile.getColName();
      Object value;
      if (cProfile.getCsType().isTimeStamp()) {
        value = startTime;
      } else if (colName != null && metricValues.containsKey(colName)) {
        value = metricValues.get(colName);
        if (value instanceof Double d && !Double.isFinite(d)) {
          value = 0.0d;
          missingCount++;
        }
      } else {
        value = 0.0d;
        missingCount++;
      }
      data.add(RowUtil.addValue(value));
    }

    if (missingCount > 0) {
      if (missingCount != lastMissingCount) {
        log.warn("HTTP prometheus: {} column(s) had missing or non-finite values and were written as 0.0; the store does not support null for these columns", missingCount);
      } else {
        log.debug("HTTP prometheus: {} column(s) missing or non-finite", missingCount);
      }
    }
    lastMissingCount = missingCount;

    dStore.putDataDirect(tableInfo.getTableName(), data);
  }
}
