package ru.dimension.ui.model.config;

import com.google.gson.annotations.SerializedName;
import lombok.Data;

@Data
public class ChartUISettings {

  public static final int MIN_CHART_HEIGHT = 100;
  public static final int MAX_CHART_HEIGHT = 4000;
  public static final int DEFAULT_CHART_HEIGHT = 200;
  public static final int MIN_CHART_DETAIL_SPLIT_PERCENT = 10;
  public static final int MAX_CHART_DETAIL_SPLIT_PERCENT = 90;
  public static final int DEFAULT_CHART_DETAIL_SPLIT_PERCENT = 50;
  public static final int MIN_COLLECT_STATUS_RECOVERY_TICKS = 1;
  public static final int MAX_COLLECT_STATUS_RECOVERY_TICKS = 120;
  public static final int DEFAULT_COLLECT_STATUS_RECOVERY_TICKS = 10;

  @SerializedName(value = "hideCustomLegend")
  private boolean hideCustomLegend = true;

  @SerializedName(value = "hideBuiltInLegend")
  private boolean hideBuiltInLegend = false;

  @SerializedName(value = "hideYAxis")
  private boolean hideYAxis = false;

  @SerializedName(value = "hideXAxis")
  private boolean hideXAxis = false;

  @SerializedName(value = "hideYAxisLabel")
  private boolean hideYAxisLabel = false;

  @SerializedName(value = "hideYAxisValues")
  private boolean hideYAxisValues = false;

  @SerializedName(value = "hideXAxisLabel")
  private boolean hideXAxisLabel = false;

  @SerializedName(value = "hideXAxisValues")
  private boolean hideXAxisValues = false;

  @SerializedName(value = "hidePlotInsets")
  private boolean hidePlotInsets = true;

  @SerializedName(value = "hideChartPadding")
  private boolean hideChartPadding = false;

  @SerializedName(value = "legendFixedSize")
  private boolean legendFixedSize = true;

  @SerializedName(value = "legendFixedWidth")
  private int legendFixedWidth = 100;

  @SerializedName(value = "valueAbbreviation")
  private boolean valueAbbreviation = true;

  @SerializedName(value = "valueAxisFixedSize")
  private boolean valueAxisFixedSize = true;

  @SerializedName(value = "valueAxisFixedWidth")
  private int valueAxisFixedWidth = 50;

  @SerializedName(value = "chartHeight")
  private int chartHeight = DEFAULT_CHART_HEIGHT;

  @SerializedName(value = "chartDetailSplitPercent")
  private int chartDetailSplitPercent = DEFAULT_CHART_DETAIL_SPLIT_PERCENT;

  @SerializedName(value = "collectStatusRecoveryTicks")
  private int collectStatusRecoveryTicks = DEFAULT_COLLECT_STATUS_RECOVERY_TICKS;

}