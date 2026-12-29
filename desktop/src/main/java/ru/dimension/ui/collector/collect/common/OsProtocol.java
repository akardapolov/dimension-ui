package ru.dimension.ui.collector.collect.common;

import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Data
@Builder
public class OsProtocol {

  private boolean local;
  private String host;
  private Integer port;
  private String username;
  @ToString.Exclude
  @EqualsAndHashCode.Exclude
  private String password;
  private OsFamily osFamily;

  public enum OsFamily {
    LINUX,
    WINDOWS
  }
}
