package ru.dimension.ui.collector.collect.prometheus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Singleton
public class ExporterParser {

  @Inject
  public ExporterParser() {
  }

  public Map<String, List<Map.Entry<String, Double>>> textToMetricKeyValue(String resp) {
    Map<String, List<Map.Entry<String, Double>>> metricKeyValue = new LinkedHashMap<>();
    parsePrometheusBlocks(resp).forEach(block -> {
      Map.Entry<MetricFamily, List<Map.Entry<String, Double>>> entry = parse(block);
      MetricFamily mf = entry.getKey();
      if (mf.getName() != null) {
        metricKeyValue.merge(mf.getName(), entry.getValue(), (existing, add) -> {
          existing.addAll(add);
          return existing;
        });
      }
    });
    return metricKeyValue;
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
          MetricType type = MetricType.getType(parts[3].trim().toLowerCase());
          metricFamily.setName(name);
          metricFamily.setMetricType(type != null ? type : MetricType.UNTYPED);
        }
        continue;
      }

      if (line.startsWith("#")) {
        continue;
      }

      if (line.matches("^[a-zA-Z_:][a-zA-Z0-9_:]*.*")) {
        Map.Entry<String, Double> kv;
        try {
          kv = getKeyAndValueFromMetricLine(line);
        } catch (IllegalArgumentException e) {
          log.warn("Skip invalid metric sample line: {} ({})", line, e.getMessage());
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

    Pattern pattern = Pattern.compile("([^{}]+)\\{(.*?)}");
    Matcher matcher = pattern.matcher(metricKeyValue.getKey());

    if (matcher.matches()) {
      String labelsPart = matcher.group(2);
      metric.setLabelPair(parseLabels(labelsPart));
    } else {
      metric.setLabelPair(new ArrayList<>());
    }

    setMetricTypeAndValue(metricFamily, metric, metricKeyValue.getValue());
    return metric;
  }

  private Map.Entry<String, Double> getKeyAndValueFromMetricLine(String line) {
    String s = line.trim();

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

  private static String getBaseMetricName(String key) {
    int brace = key.indexOf('{');
    return brace >= 0 ? key.substring(0, brace) : key;
  }

  private static Double parsePrometheusDouble(String token) {
    return switch (token) {
      case "NaN" -> Double.NaN;
      case "+Inf", "Inf" -> Double.POSITIVE_INFINITY;
      case "-Inf" -> Double.NEGATIVE_INFINITY;
      default -> Double.valueOf(token);
    };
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
