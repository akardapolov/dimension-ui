package ru.dimension.ui.model.config;

import com.google.gson.annotations.SerializedName;
import lombok.EqualsAndHashCode;
import lombok.Data;

@EqualsAndHashCode(callSuper = true)
@Data
public class UISettings extends ConfigEntity {

  @SerializedName(value = "chartSettings")
  private ChartUISettings chartSettings;

  @SerializedName(value = "modelNavigationMode")
  private ModelNavigationMode modelNavigationMode = ModelNavigationMode.TREE;

  @SerializedName(value = "workspaceModelNavigationMode")
  private ModelNavigationMode workspaceModelNavigationMode;

  @SerializedName(value = "dashboardModelNavigationMode")
  private ModelNavigationMode dashboardModelNavigationMode;

  @SerializedName(value = "playgroundModelNavigationMode")
  private ModelNavigationMode playgroundModelNavigationMode;

  public UISettings() {
    this.setId(1);
    this.setName("ui_settings");
    this.chartSettings = new ChartUISettings();
  }

  public ModelNavigationMode getModelNavigationMode() {
    return modelNavigationMode == null ? ModelNavigationMode.TREE : modelNavigationMode;
  }

  public ModelNavigationMode getWorkspaceModelNavigationMode() {
    return workspaceModelNavigationMode != null ? workspaceModelNavigationMode : getModelNavigationMode();
  }

  public ModelNavigationMode getDashboardModelNavigationMode() {
    return dashboardModelNavigationMode != null ? dashboardModelNavigationMode : getModelNavigationMode();
  }

  public ModelNavigationMode getPlaygroundModelNavigationMode() {
    return playgroundModelNavigationMode != null ? playgroundModelNavigationMode : getModelNavigationMode();
  }

}
