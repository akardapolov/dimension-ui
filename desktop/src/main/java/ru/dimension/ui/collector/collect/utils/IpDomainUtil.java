package ru.dimension.ui.collector.collect.utils;

import org.apache.hc.core5.net.InetAddressUtils;

public class IpDomainUtil {

  public static boolean isIpv6(String ipDomain) {
    return InetAddressUtils.isIPv6Address(ipDomain);
  }
}
