package ru.dimension.ui.collector.collect.common;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OsProtocol {

  private boolean local;
  private String host;
  private Integer port;
  private String username;
  private String password;
  private OsFamily osFamily;

  public enum OsFamily {
    LINUX,
    WINDOWS
  }
}
