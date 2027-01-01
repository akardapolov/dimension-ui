package ru.dimension.ui.state;

public class AutoDetailConfig {

  public static final String PIVOT_FUNCTION_COUNT = "COUNT";
  public static final String PIVOT_FUNCTION_SUM = "SUM";
  public static final String PIVOT_FUNCTION_SUM_TOTAL = "SUM_TOTAL";

  private volatile boolean detailAuto;

  private volatile RawDisplayMode rawDisplayMode = RawDisplayMode.TABLE;

  private volatile BreakdownDisplayMode breakdownDisplayMode = BreakdownDisplayMode.SHORT;

  private volatile int breakdownColumns = 3;

  private volatile String pivotColumnName;

  private volatile String pivotFunction = PIVOT_FUNCTION_COUNT;

  public boolean isDetailAuto() {
    return detailAuto;
  }

  public void setDetailAuto(boolean detailAuto) {
    this.detailAuto = detailAuto;
  }

  public RawDisplayMode getRawDisplayMode() {
    return rawDisplayMode == null ? RawDisplayMode.TABLE : rawDisplayMode;
  }

  public void setRawDisplayMode(RawDisplayMode rawDisplayMode) {
    this.rawDisplayMode = rawDisplayMode == null ? RawDisplayMode.TABLE : rawDisplayMode;
  }

  public BreakdownDisplayMode getBreakdownDisplayMode() {
    return breakdownDisplayMode == null ? BreakdownDisplayMode.SHORT : breakdownDisplayMode;
  }

  public void setBreakdownDisplayMode(BreakdownDisplayMode breakdownDisplayMode) {
    this.breakdownDisplayMode = breakdownDisplayMode == null ? BreakdownDisplayMode.SHORT : breakdownDisplayMode;
  }

  public int getBreakdownColumns() {
    return breakdownColumns <= 0 ? 3 : breakdownColumns;
  }

  public void setBreakdownColumns(int breakdownColumns) {
    this.breakdownColumns = breakdownColumns;
  }

  public String getPivotColumnName() {
    return pivotColumnName;
  }

  public void setPivotColumnName(String pivotColumnName) {
    this.pivotColumnName = pivotColumnName;
  }

  public String getPivotFunction() {
    return pivotFunction == null ? PIVOT_FUNCTION_COUNT : pivotFunction;
  }

  public void setPivotFunction(String pivotFunction) {
    this.pivotFunction = pivotFunction == null ? PIVOT_FUNCTION_COUNT : pivotFunction;
  }

  public boolean isAnyEnabled() {
    return detailAuto;
  }
}
