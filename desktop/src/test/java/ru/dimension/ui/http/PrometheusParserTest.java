package ru.dimension.ui.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import lombok.extern.log4j.Log4j2;
import org.junit.jupiter.api.Test;
import ru.dimension.ui.collector.collect.prometheus.ExporterParser;
import ru.dimension.ui.collector.collect.prometheus.MetricFamily;
import ru.dimension.ui.collector.collect.prometheus.MetricType;

@Log4j2
public class PrometheusParserTest {

  @Test
  public void textToMetricFamilyTest() throws IOException {
    String resp = getTestData("response", "spring_boot_prometheus.json");

    ExporterParser parser = new ExporterParser();

    Map<String, MetricFamily> map = parser.textToMetric(resp);

    assertEqualsMetricFamily(map);
  }

  @Test
  public void textToMetricKeyValueTest() throws IOException {
    String resp = getTestData("response", "spring_boot_prometheus.json");

    ExporterParser parser = new ExporterParser();

    Map<String, List<Entry<String, Double>>> metricFamilyMap = parser.textToMetricKeyValue(resp);

    metricFamilyMap.forEach((key, val) -> assertTrue(val.stream().anyMatch(f -> f.getKey().startsWith(key))));
  }

  @Test
  public void metricValuesAndTypesTest() throws IOException {
    String resp = getTestData("response", "spring_boot_prometheus.json");

    ExporterParser parser = new ExporterParser();

    Map<String, MetricFamily> map = parser.textToMetric(resp);

    MetricFamily jetty = map.get("jetty_threads_idle");
    assertEquals(MetricType.GAUGE, jetty.getMetricType());
    assertEquals(1, jetty.getMetricList().size());
    assertEquals(2.0, jetty.getMetricList().getFirst().getGauge().getValue(), 0.0);
    assertEquals("The number of idle threads in the pool", jetty.getHelp());

    MetricFamily counter = map.get("jvm_classes_unloaded_classes_total");
    assertEquals(MetricType.COUNTER, counter.getMetricType());
    assertEquals(0.0, counter.getMetricList().getFirst().getCounter().getValue(), 0.0);

    MetricFamily summary = map.get("http_server_requests_seconds");
    assertEquals(MetricType.SUMMARY, summary.getMetricType());
    assertEquals(4, summary.getMetricList().size());

    MetricFamily labeled = map.get("jvm_memory_committed_bytes");
    assertEquals(6, labeled.getMetricList().size());
    MetricFamily.Metric first = labeled.getMetricList().getFirst();
    assertEquals("area", first.getLabelPair().getFirst().getName());
    assertEquals("heap", first.getLabelPair().getFirst().getValue());
    assertEquals("id", first.getLabelPair().get(1).getName());
    assertEquals("G1 Survivor Space", first.getLabelPair().get(1).getValue());
    assertEquals(4194304.0, first.getGauge().getValue(), 0.0);
  }

  @Test
  public void samplesWithoutHeaderTest() {
    String resp = String.join("\n",
                              "plain_metric 5.0",
                              "other_metric{a=\"1\",} 7.0");

    ExporterParser parser = new ExporterParser();

    Map<String, MetricFamily> map = parser.textToMetric(resp);

    assertEquals(2, map.size());
    assertEquals(MetricType.UNTYPED, map.get("plain_metric").getMetricType());
    assertEquals(5.0, map.get("plain_metric").getMetricList().getFirst().getUntyped().getValue(), 0.0);
    assertEquals(7.0, map.get("other_metric").getMetricList().getFirst().getUntyped().getValue(), 0.0);
    assertEquals("a", map.get("other_metric").getMetricList().getFirst().getLabelPair().getFirst().getName());
    assertEquals("1", map.get("other_metric").getMetricList().getFirst().getLabelPair().getFirst().getValue());
  }

  @Test
  public void specialValuesAndTimestampTest() {
    String resp = String.join("\n",
                              "# TYPE nan_metric gauge",
                              "nan_metric NaN",
                              "# TYPE pos_inf_metric gauge",
                              "pos_inf_metric +Inf",
                              "# TYPE neg_inf_metric gauge",
                              "neg_inf_metric -Inf",
                              "# TYPE timestamped_metric gauge",
                              "timestamped_metric 1.5 1700000000000");

    ExporterParser parser = new ExporterParser();

    Map<String, MetricFamily> map = parser.textToMetric(resp);

    assertTrue(Double.isNaN(map.get("nan_metric").getMetricList().getFirst().getGauge().getValue()));
    assertEquals(Double.POSITIVE_INFINITY, map.get("pos_inf_metric").getMetricList().getFirst().getGauge().getValue(), 0.0);
    assertEquals(Double.NEGATIVE_INFINITY, map.get("neg_inf_metric").getMetricList().getFirst().getGauge().getValue(), 0.0);
    assertEquals(1.5, map.get("timestamped_metric").getMetricList().getFirst().getGauge().getValue(), 0.0);
  }

  @Test
  public void labelsWithCommaEqualsAndEscapesTest() {
    String resp = String.join("\n",
                              "# TYPE escaped gauge",
                              "escaped{path=\"/a,b\",eq=\"x=y\",quoted=\"a\\\"b\",backslash=\"a\\\\b\",newline=\"a\\nb\",} 3.0");

    ExporterParser parser = new ExporterParser();

    Map<String, MetricFamily> map = parser.textToMetric(resp);

    List<MetricFamily.Label> labels = map.get("escaped").getMetricList().getFirst().getLabelPair();
    assertEquals(5, labels.size());
    assertEquals("/a,b", labels.get(0).getValue());
    assertEquals("x=y", labels.get(1).getValue());
    assertEquals("a\"b", labels.get(2).getValue());
    assertEquals("a\\b", labels.get(3).getValue());
    assertEquals("a\nb", labels.get(4).getValue());
  }

  @Test
  public void invalidSampleLineSkippedTest() {
    String resp = String.join("\n",
                              "# TYPE mixed gauge",
                              "good_metric 1.0",
                              "bad_metric not_a_number",
                              "valueless_metric");

    ExporterParser parser = new ExporterParser();

    Map<String, MetricFamily> map = parser.textToMetric(resp);

    assertEquals(1, map.size());
    assertEquals(1, map.get("mixed").getMetricList().size());
    assertEquals(1.0, map.get("mixed").getMetricList().getFirst().getGauge().getValue(), 0.0);
  }

  @Test
  public void duplicateFamilyBlocksMergedTest() {
    String resp = String.join("\n",
                              "# TYPE m gauge",
                              "m 1.0",
                              "# TYPE m gauge",
                              "m 2.0");

    ExporterParser parser = new ExporterParser();

    Map<String, MetricFamily> map = parser.textToMetric(resp);
    Map<String, List<Entry<String, Double>>> kvMap = parser.textToMetricKeyValue(resp);

    assertEquals(1, map.size());
    assertEquals(2, map.get("m").getMetricList().size());
    assertEquals(2, kvMap.get("m").size());
  }

  @Test
  public void openMetricsNameWithColonTest() {
    String resp = String.join("\n",
                              "# TYPE target_info info",
                              "target_info{env=\"prod\",} 1.0");

    ExporterParser parser = new ExporterParser();

    Map<String, MetricFamily> map = parser.textToMetric(resp);

    assertFalse(map.isEmpty());
    assertEquals(1, map.get("target_info").getMetricList().size());
  }

  private void assertEqualsMetricFamily(Map<String, MetricFamily> map) {
    assertEquals("jetty_threads_idle", map.get("jetty_threads_idle").getName());
    assertEquals("jvm_gc_memory_promoted_bytes_total", map.get("jvm_gc_memory_promoted_bytes_total").getName());
    assertEquals("jetty_threads_jobs", map.get("jetty_threads_jobs").getName());
    assertEquals("hikaricp_connections_active", map.get("hikaricp_connections_active").getName());
    assertEquals("hikaricp_connections_acquire_seconds_max", map.get("hikaricp_connections_acquire_seconds_max")
        .getName());
    assertEquals("jvm_gc_memory_allocated_bytes_total", map.get("jvm_gc_memory_allocated_bytes_total").getName());
    assertEquals("jvm_threads_daemon_threads", map.get("jvm_threads_daemon_threads").getName());
    assertEquals("process_start_time_seconds", map.get("process_start_time_seconds").getName());
    assertEquals("jvm_classes_loaded_classes", map.get("jvm_classes_loaded_classes").getName());
    assertEquals("jvm_gc_max_data_size_bytes", map.get("jvm_gc_max_data_size_bytes").getName());
    assertEquals("jvm_buffer_total_capacity_bytes", map.get("jvm_buffer_total_capacity_bytes").getName());
    assertEquals("hikaricp_connections", map.get("hikaricp_connections").getName());
    assertEquals("jvm_buffer_memory_used_bytes", map.get("jvm_buffer_memory_used_bytes").getName());
    assertEquals("hikaricp_connections_acquire_seconds", map.get("hikaricp_connections_acquire_seconds").getName());
    assertEquals("hikaricp_connections_usage_seconds_max", map.get("hikaricp_connections_usage_seconds_max").getName());
    assertEquals("jetty_threads_current", map.get("jetty_threads_current").getName());
    assertEquals("hikaricp_connections_usage_seconds", map.get("hikaricp_connections_usage_seconds").getName());
    assertEquals("http_server_requests_seconds", map.get("http_server_requests_seconds").getName());
    assertEquals("jdbc_connections_idle", map.get("jdbc_connections_idle").getName());
    assertEquals("system_cpu_count", map.get("system_cpu_count").getName());
    assertEquals("process_uptime_seconds", map.get("process_uptime_seconds").getName());
    assertEquals("jvm_threads_states_threads", map.get("jvm_threads_states_threads").getName());
    assertEquals("jvm_memory_committed_bytes", map.get("jvm_memory_committed_bytes").getName());
    assertEquals("jetty_threads_config_max", map.get("jetty_threads_config_max").getName());
    assertEquals("jdbc_connections_min", map.get("jdbc_connections_min").getName());
    assertEquals("jvm_gc_pause_seconds_max", map.get("jvm_gc_pause_seconds_max").getName());
    assertEquals("system_cpu_usage", map.get("system_cpu_usage").getName());
    assertEquals("hikaricp_connections_pending", map.get("hikaricp_connections_pending").getName());
    assertEquals("jvm_threads_peak_threads", map.get("jvm_threads_peak_threads").getName());
    assertEquals("jvm_memory_used_bytes", map.get("jvm_memory_used_bytes").getName());
    assertEquals("process_cpu_usage", map.get("process_cpu_usage").getName());
    assertEquals("http_server_requests_seconds_max", map.get("http_server_requests_seconds_max").getName());
    assertEquals("jvm_gc_pause_seconds", map.get("jvm_gc_pause_seconds").getName());
    assertEquals("jetty_threads_config_min", map.get("jetty_threads_config_min").getName());
    assertEquals("hikaricp_connections_creation_seconds", map.get("hikaricp_connections_creation_seconds").getName());
    assertEquals("jvm_memory_max_bytes", map.get("jvm_memory_max_bytes").getName());
    assertEquals("jdbc_connections_active", map.get("jdbc_connections_active").getName());
    assertEquals("jdbc_connections_max", map.get("jdbc_connections_max").getName());
    assertEquals("jvm_gc_live_data_size_bytes", map.get("jvm_gc_live_data_size_bytes").getName());
    assertEquals("hikaricp_connections_idle", map.get("hikaricp_connections_idle").getName());
    assertEquals("hikaricp_connections_timeout_total", map.get("hikaricp_connections_timeout_total").getName());
    assertEquals("hikaricp_connections_max", map.get("hikaricp_connections_max").getName());
    assertEquals("jvm_threads_live_threads", map.get("jvm_threads_live_threads").getName());
    assertEquals("logback_events_total", map.get("logback_events_total").getName());
    assertEquals("jvm_classes_unloaded_classes_total", map.get("jvm_classes_unloaded_classes_total").getName());
    assertEquals("jvm_buffer_count_buffers", map.get("jvm_buffer_count_buffers").getName());
    assertEquals("jetty_threads_busy", map.get("jetty_threads_busy").getName());
    assertEquals("hikaricp_connections_min", map.get("hikaricp_connections_min").getName());
    assertEquals("hikaricp_connections_creation_seconds_max", map.get("hikaricp_connections_creation_seconds_max")
        .getName());
  }

  protected String getTestData(String dirName,
                               String fileName) throws IOException {
    return Files.readString(Paths.get("src", "test", "resources", dirName, fileName));
  }
}
