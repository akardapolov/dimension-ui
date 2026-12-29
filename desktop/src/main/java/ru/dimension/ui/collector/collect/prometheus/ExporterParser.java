package ru.dimension.ui.collector.collect.prometheus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.extern.log4j.Log4j2;

@Log4j2
@Singleton
public class ExporterParser {

  private static final Pattern METRIC_LINE_PATTERN = Pattern.compile("^[a-zA-Z_:][a-zA-Z0-9_:]*");

  private static final Pattern LABELS_PATTERN = Pattern.compile("([^{}]+)\\{(.*?)}");

  @Inject
  public ExporterParser() {
  }

  public Map<String, List<Map.Entry<String, Double>>> textToMetricKeyValue(String resp) {
    Map<String, List<Map.Entry<String, Double>>> metricKeyValue = new LinkedHashMap<>();
    if (resp == null || resp.isBlank()) {
      return metricKeyValue;
    }
    for (String raw : resp.lines().toList()) {
      String line = raw == null ? "" : raw.trim();
      if (line.isEmpty() || line.startsWith("#")) {
        continue;
      }
      if (METRIC_LINE_PATTERN.matcher(line).find()) {
        try {
          Map.Entry<String, Double> kv = getKeyAndValueFromMetricLine(line);
          String key = getBaseMetricName(kv.getKey());
          metricKeyValue.computeIfAbsent(key, k -> new ArrayList<>()).add(kv);
        } catch (IllegalArgumentException e) {
          log.debug("Skip invalid metric sample line: {} ({})", line, e.getMessage());
        }
      }
    }
    return metricKeyValue;
  }

  public static List<String> parsePrometheusBlocks(String prometheusData) {
    if (prometheusData == null || prometheusData.isBlank()) {
      return List.of();
    }

    List<String> blocks = new ArrayList<>();
    StringBuilder current = null;
    boolean inFamily = false;
    boolean sawSample = false;

    for (String raw : prometheusData.lines().toList()) {
      String line = raw == null ? "" : raw.trim();
      if (line.isEmpty()) {
        continue;
      }

      if (line.startsWith("# HELP ")) {
        if (current != null) {
          blocks.add(current.toString().trim());
        }
        current = new StringBuilder(line);
        inFamily = true;
        sawSample = false;
      } else if (line.startsWith("# TYPE ")) {
        if (current != null && inFamily && !sawSample) {
          current.append('\n').append(line);
        } else {
          if (current != null) {
            blocks.add(current.toString().trim());
          }
          current = new StringBuilder(line);
          inFamily = true;
          sawSample = false;
        }
      } else if (line.startsWith("#")) {
        if (current != null && inFamily) {
          current.append('\n').append(line);
        }
      } else {
        if (current != null && inFamily) {
          current.append('\n').append(line);
          sawSample = true;
        } else {
          if (current != null) {
            blocks.add(current.toString().trim());
          }
          current = new StringBuilder(line);
          sawSample = true;
        }
      }
    }

    if (current != null) {
      blocks.add(current.toString().trim());
    }

    return blocks;
  }

  private Map.Entry<String, Double> getKeyAndValueFromMetricLine(String line) {
    String s = line.trim();

    s = stripExemplar(s);

    int keyEnd;
    int lastBrace = s.lastIndexOf('}');
    if (lastBrace >= 0) {
      keyEnd = lastBrace + 1;
    } else {
      keyEnd = firstWhitespaceIndex(s);
      if (keyEnd < 0) {
        throw new IllegalArgumentException("Invalid metric sample line: " + line);
      }
    }

    String key = s.substring(0, keyEnd).trim();
    String tail = s.substring(keyEnd).trim();
    if (tail.isEmpty()) {
      throw new IllegalArgumentException("Invalid metric sample line (no value): " + line);
    }

    String[] tailTokens = tail.split("\\s+");
    String valueToken = tailTokens[0];

    return Map.entry(key, parsePrometheusDouble(valueToken));
  }

  private static int firstWhitespaceIndex(String s) {
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == ' ' || c == '\t') return i;
    }
    return -1;
  }

  private static String stripExemplar(String s) {
    int inQuote = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '"') {
        int backslashes = 0;
        for (int j = i - 1; j >= 0 && s.charAt(j) == '\\'; j--) {
          backslashes++;
        }
        if (backslashes % 2 == 0) {
          inQuote = 1 - inQuote;
        }
      } else if (c == '#' && inQuote == 0) {
        return s.substring(0, i).trim();
      }
    }
    return s;
  }

  private static String getBaseMetricName(String key) {
    int brace = key.indexOf('{');
    return brace >= 0 ? key.substring(0, brace) : key;
  }

  private static final Pattern PROMETHEUS_NUMBER_PATTERN =
      Pattern.compile("^[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?$");

  private static Double parsePrometheusDouble(String token) {
    String upper = token.toUpperCase(java.util.Locale.ROOT);
    switch (upper) {
      case "NAN" -> {
        return Double.NaN;
      }
      case "INF", "+INF", "INFINITY", "+INFINITY" -> {
        return Double.POSITIVE_INFINITY;
      }
      case "-INF", "-INFINITY" -> {
        return Double.NEGATIVE_INFINITY;
      }
      default -> {
        if (!PROMETHEUS_NUMBER_PATTERN.matcher(token).matches()) {
          throw new IllegalArgumentException("Invalid prometheus metric value: " + token);
        }
        return Double.parseDouble(token);
      }
    }
  }

  public Map<String, MetricFamily> textToMetric(String resp) {
    Map<String, MetricFamily> metricMap = new LinkedHashMap<>();
    parsePrometheusBlocks(resp).forEach(block -> {
      MetricFamily metricFamily = parse(block).getKey();
      if (metricFamily.getName() != null) {
        metricMap.merge(metricFamily.getName(), metricFamily, (existing, add) -> {
          if (existing.getHelp() == null) {
            existing.setHelp(add.getHelp());
          }
          if (existing.getMetricType() == null) {
            existing.setMetricType(add.getMetricType());
          }
          if (existing.getMetricList() == null) {
            existing.setMetricList(add.getMetricList());
          } else if (add.getMetricList() != null) {
            existing.getMetricList().addAll(add.getMetricList());
          }
          return existing;
        });
      }
    });
    return metricMap;
  }

  public Map.Entry<MetricFamily, List<Map.Entry<String, Double>>> parse(String prometheusData) {
    List<String> lines = prometheusData == null ? List.<String>of() : prometheusData.lines().toList();

    MetricFamily metricFamily = new MetricFamily();
    List<Map.Entry<String, Double>> metricKeyValueList = new ArrayList<>();
    List<MetricFamily.Metric> metrics = new ArrayList<>();

    for (String raw : lines) {
      String line = raw == null ? "" : raw.trim();
      if (line.isEmpty()) continue;

      if (line.startsWith("# HELP ")) {
        String[] parts = line.split("\\s+", 4);
        if (parts.length >= 3) {
          String name = parts[2];
          String help = parts.length == 4 ? parts[3] : "";
          if (metricFamily.getName() == null) {
            metricFamily.setName(name);
          }
          metricFamily.setHelp(help);
        }
        continue;
      }

      if (line.startsWith("# TYPE ")) {
        String[] parts = line.split("\\s+", 4);
        if (parts.length >= 4) {
          String name = parts[2];
          MetricType type = MetricType.getType(parts[3].trim().toLowerCase(java.util.Locale.ROOT));
          metricFamily.setName(name);
          metricFamily.setMetricType(type != null ? type : MetricType.UNTYPED);
        }
        continue;
      }

      if (line.startsWith("#")) {
        continue;
      }

      if (METRIC_LINE_PATTERN.matcher(line).find()) {
        Map.Entry<String, Double> kv;
        try {
          kv = getKeyAndValueFromMetricLine(line);
        } catch (IllegalArgumentException e) {
          log.debug("Skip invalid metric sample line: {} ({})", line, e.getMessage());
          continue;
        }
        metricKeyValueList.add(kv);

        if (metricFamily.getMetricType() == null) {
          metricFamily.setMetricType(MetricType.UNTYPED);
        }
        if (metricFamily.getName() == null) {
          metricFamily.setName(getBaseMetricName(kv.getKey()));
        }

        MetricFamily.Metric m = parseMetricLine(kv, metricFamily);
        metrics.add(m);
      }
    }

    metricFamily.setMetricList(metrics);
    return Map.entry(metricFamily, metricKeyValueList);
  }

  private MetricFamily.Metric parseMetricLine(Map.Entry<String, Double> metricKeyValue,
                                              MetricFamily metricFamily) {
    MetricFamily.Metric metric = new MetricFamily.Metric();

    Matcher matcher = LABELS_PATTERN.matcher(metricKeyValue.getKey());

    if (matcher.matches()) {
      String labelsPart = matcher.group(2);
      metric.setLabelPair(parseLabels(labelsPart));
    } else {
      metric.setLabelPair(new ArrayList<>());
    }

    setMetricTypeAndValue(metricFamily, metric, metricKeyValue.getValue());
    return metric;
  }

  private List<MetricFamily.Label> parseLabels(String labelsPart) {
    List<MetricFamily.Label> labels = new ArrayList<>();
    if (labelsPart == null || labelsPart.isBlank()) {
      return labels;
    }

    int i = 0;
    int n = labelsPart.length();

    while (i < n) {
      while (i < n && (Character.isWhitespace(labelsPart.charAt(i)) || labelsPart.charAt(i) == ',')) {
        i++;
      }
      if (i >= n) {
        break;
      }

      int eq = labelsPart.indexOf('=', i);
      if (eq < 0) {
        break;
      }
      String name = labelsPart.substring(i, eq).trim();
      i = eq + 1;

      while (i < n && Character.isWhitespace(labelsPart.charAt(i))) {
        i++;
      }

      if (i >= n) {
        break;
      }

      if (labelsPart.charAt(i) != '"') {
        int comma = labelsPart.indexOf(',', i);
        int end = comma < 0 ? n : comma;
        if (!name.isEmpty() && end > i) {
          labels.add(newLabel(name, labelsPart.substring(i, end).trim()));
        }
        i = comma < 0 ? n : comma + 1;
        continue;
      }

      i++;
      StringBuilder value = new StringBuilder();
      boolean closed = false;
      while (i < n) {
        char c = labelsPart.charAt(i);
        if (c == '\\' && i + 1 < n) {
          char next = labelsPart.charAt(i + 1);
          value.append(unescape(next));
          i += 2;
        } else if (c == '"') {
          i++;
          closed = true;
          break;
        } else {
          value.append(c);
          i++;
        }
      }

      if (!name.isEmpty() && closed) {
        labels.add(newLabel(name, value.toString()));
      }
    }

    return labels;
  }

  private static char unescape(char escaped) {
    return switch (escaped) {
      case 'n' -> '\n';
      case 't' -> '\t';
      case '\\' -> '\\';
      case '"' -> '"';
      default -> escaped;
    };
  }

  private static MetricFamily.Label newLabel(String name, String value) {
    MetricFamily.Label label = new MetricFamily.Label();
    label.setName(name);
    label.setValue(value);
    return label;
  }

  private void setMetricTypeAndValue(MetricFamily metricFamily,
                                     MetricFamily.Metric metric,
                                     Double value) {
    MetricType type = metricFamily.getMetricType();
    if (type == null) {
      type = MetricType.UNTYPED;
      metricFamily.setMetricType(type);
    }

    switch (type) {
      case INFO -> {
        MetricFamily.Info info = new MetricFamily.Info();
        info.setValue(value);
        metric.setInfo(info);
      }
      case COUNTER -> {
        MetricFamily.Counter counter = new MetricFamily.Counter();
        counter.setValue(value);
        metric.setCounter(counter);
      }
      case GAUGE -> {
        MetricFamily.Gauge gauge = new MetricFamily.Gauge();
        gauge.setValue(value);
        metric.setGauge(gauge);
      }
      case UNTYPED -> {
        MetricFamily.Untyped untyped = new MetricFamily.Untyped();
        untyped.setValue(value);
        metric.setUntyped(untyped);
      }
      case SUMMARY, HISTOGRAM -> {
        log.debug("SUMMARY/HISTOGRAM not fully supported yet. Storing as GAUGE.");
        MetricFamily.Gauge gauge = new MetricFamily.Gauge();
        gauge.setValue(value);
        metric.setGauge(gauge);
      }
      default -> throw new IllegalStateException("Unsupported metric type: " + type);
    }
  }
}
