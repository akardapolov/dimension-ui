package ru.dimension.ui.model.config;

import com.google.gson.annotations.SerializedName;
import lombok.Data;

@Data
public class ChartUISettings {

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

}