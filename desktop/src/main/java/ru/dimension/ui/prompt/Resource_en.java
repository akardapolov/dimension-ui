package ru.dimension.ui.prompt;

import java.util.ListResourceBundle;

public class Resource_en extends ListResourceBundle {

  private static final Object[][]
      prtText =
      {
          {"pName", "Profile name"},
          {"pDesc", "Profile description"},
          {"tName", "Task name"},
          {"tDesc", "Task description"},
          {"cName", "Connection name"},
          {"cURL", "Connection URL"},
          {"cUserName", "User name"},
          {"cPass", "Password"},
          {"cJar", "Jar-file path"},
          {"cDriver", "Driver"},
          {"cJmxURL", "JMX host:port or service:jmx url, empty for local JVM"},
          {"cJmxHint", "Empty URL monitors this application JVM (local mode). Remote credentials are sent unencrypted (no SSL)"},
          {"cOsURL", "host:port for remote SSH collection, empty for the local machine"},
          {"cOsHint", "Empty URL collects CPU, memory, swap and processes of this machine. Remote collection over SSH is not available yet"},
          {"qName", "Query name"},
          {"qDesc", "Query description"},
          {"qSqlText", "SQL text"},
          {"mTableName", "Table name"},
          {"mTableType", "Table type"},
          {"mTableIndex", "Table index type"},
          {"mTimestamp", "Timestamp of table"},
          {"loadMeta", "Load metadata from database"},
          {"metricName", "Metric name"},
          {"metricDef", "Default"},
          {"xAxis", "X axis value"},
          {"yAxis", "Y axis value"},

          {"btnNew", "New"},
          {"btnCopy", "Copy"},
          {"btnDel", "Delete"},
          {"btnEdit", "Edit"},
          {"btnSave", "Save"},
          {"btnCancel", "Cancel"},

          {"sysErrMsg", "System error, see application message log"},

          {"chartDetailsHint", "To get details, click the Details button"},

          {"percentilesTabSettings", "Settings"},
          {"percentilesTabWindow", "Window (seconds):"},
          {"percentilesTabNoteNumeric",
               "Percentiles are exact (nearest-rank) over the raw column values inside each "
               + "{0} bucket; empty buckets are gaps. "
               + "P50/P90/P95/P99 are drawn only with at least 2/10/20/100 values in a bucket, "
               + "otherwise they would just repeat the maximum. "
               + "Top: {1}. Bottom: {2}."},
          {"percentilesTabNoteCount",
               "Mean and percentiles are computed over per-bucket rates, i.e. count per {0}, "
               + "in a centered window of {1} buckets (≈ {2}), so they line up with the event and use the same unit as the main chart. "
               + "Buckets with no rows are not drawn and are excluded from the window. "
               + "Bucket ≈ {3}. Points whose window holds fewer than {4} buckets are not drawn. "
               + "P50/P90/P95/P99 are drawn only with at least 2/10/20/100 {5} in the window, otherwise they would just repeat the maximum."},
          {"percentilesTabNoteCountEmpty",
               "Not enough buckets in the selected range ({0}) - widen the period or enlarge the window."},
          {"percentilesTabP99Hint",
               "P99 needs at least {0} buckets (≈ {1})"},
          {"percentilesTabMeanWindow", "Mean (window {0})"},
          {"percentilesTabCountPerBucket", "Count / bucket"},
          {"percentilesTabCountPerBucketClass", "Count / bucket: {0}"},
          {"percentilesTabBottomLabel", "Percentiles"},
          {"percentilesTabBottomRate", "Mean / percentiles (rate{0})"},
          {"percentilesTabBottomRaw", "Mean / percentiles (raw values)"},
          {"percentilesTabNoData", "No data in the selected range."},
          {"percentilesTabLoading", "Loading, please wait..."},
          {"percentilesTabUnsupported", "Percentiles are supported for BerkeleyDB storage only."},
          {"percentilesTabUnsupportedType", "Percentiles are not available for this column type."},
          {"percentilesTabLoadFailed", "Cannot load percentiles. See log for details."},
          {"percentilesTabUnitSecond", "second"},
          {"percentilesTabUnitMinute", "minute"},
          {"percentilesTabUnitHour", "hour"},
          {"percentilesTabUnitDay", "day"},
          {"percentilesTabUnitBucket", "bucket"},

          {"collectStatusSlow", "Source is slow, data arrives about every {0} s"},
          {"collectStatusStalled", "No data for {0} s"},
          {"collectStatusError", "Collection error: {0}"},
          {"collectStatusCountdown", "Next update in {0} s"},
          {"collectStatusShortOk", "OK"},
          {"collectStatusShortSlow", "Slow"},
          {"collectStatusShortStalled", "No data"},
          {"collectStatusShortError", "Error"},
          {"collectStatusTooltipLastPoint", "Last data point"},
          {"collectStatusTooltipLag", "Current lag"},
          {"collectStatusTooltipTypical", "Typical update interval"}
      };

  @Override
  protected Object[][] getContents() {
    return prtText;
  }
}
