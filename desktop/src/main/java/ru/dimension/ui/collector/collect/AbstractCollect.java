package ru.dimension.ui.collector.collect;

public abstract class AbstractCollect implements AutoCloseable {

  protected static final int RESULT_SET_FETCH_SIZE = 10000;

  private volatile String lastCollectError;

  public abstract void collect();

  public abstract String getProtocol();

  public String getLastCollectError() {
    return lastCollectError;
  }

  protected void markCollectFailure(String error) {
    this.lastCollectError = error;
  }

  protected void markCollectSuccess() {
    this.lastCollectError = null;
  }

  @Override
  public void close() {
  }
}
