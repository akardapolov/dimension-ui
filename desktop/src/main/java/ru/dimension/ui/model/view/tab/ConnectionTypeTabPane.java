package ru.dimension.ui.model.view.tab;

public enum ConnectionTypeTabPane {
  JDBC("JDBC"),
  HTTP("HTTP"),
  JMX("JMX"),
  OS("OS");

  private final String name;

  ConnectionTypeTabPane(String name) {
    this.name = name;
  }

  public String getName() {
    return this.name;
  }

}
