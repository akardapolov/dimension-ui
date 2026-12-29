package ru.dimension.ui.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.dimension.ui.collector.collect.common.HttpProtocol;

class HttpProtocolTest {

  @Test
  void parseUrlWithParamWithoutValue() {
    HttpProtocol protocol = new HttpProtocol();
    assertDoesNotThrow(() -> protocol.parseUrl("http://host:9100/metrics?debug"));
    assertNotNull(protocol.getParams());
    assertEquals(1, protocol.getParams().size());
    Map.Entry<String, String> entry = protocol.getParams().get(0);
    assertEquals("debug", entry.getKey());
    assertEquals(null, entry.getValue());
  }

  @Test
  void parseUrlWithNormalParam() {
    HttpProtocol protocol = new HttpProtocol();
    assertDoesNotThrow(() -> protocol.parseUrl("http://host:9100/metrics?foo=bar"));
    assertEquals(1, protocol.getParams().size());
    Map.Entry<String, String> entry = protocol.getParams().get(0);
    assertEquals("foo", entry.getKey());
    assertEquals("bar", entry.getValue());
  }

  @Test
  void parseUrlWithMultipleParams() {
    HttpProtocol protocol = new HttpProtocol();
    assertDoesNotThrow(() -> protocol.parseUrl("http://host:9100/metrics?a=1&b=2&c"));
    assertEquals(3, protocol.getParams().size());
    assertEquals("a", protocol.getParams().get(0).getKey());
    assertEquals("1", protocol.getParams().get(0).getValue());
    assertEquals("b", protocol.getParams().get(1).getKey());
    assertEquals("2", protocol.getParams().get(1).getValue());
    assertEquals("c", protocol.getParams().get(2).getKey());
    assertEquals(null, protocol.getParams().get(2).getValue());
  }

  @Test
  void parseUrlCaseInsensitiveScheme() {
    HttpProtocol protocol = new HttpProtocol();
    assertDoesNotThrow(() -> protocol.parseUrl("HTTPS://host:443/metrics"));
    assertEquals("true", protocol.getSsl());
  }

  @Test
  void parseUrlClearsPreviousParams() {
    HttpProtocol protocol = new HttpProtocol();
    assertDoesNotThrow(() -> protocol.parseUrl("http://host:9100/metrics?a=1"));
    assertEquals(1, protocol.getParams().size());
    assertDoesNotThrow(() -> protocol.parseUrl("http://host:9100/metrics?b=2"));
    assertEquals(1, protocol.getParams().size());
    assertEquals("b", protocol.getParams().get(0).getKey());
    assertEquals("2", protocol.getParams().get(0).getValue());
  }

  @Test
  void parseUrlIpv6() {
    HttpProtocol protocol = new HttpProtocol();
    assertDoesNotThrow(() -> protocol.parseUrl("http://[::1]:9100/metrics"));
    assertEquals("::1", protocol.getHost());
    assertEquals(9100, protocol.getPort());
  }

  @Test
  void parseUrlInvalidScheme() {
    HttpProtocol protocol = new HttpProtocol();
    org.junit.jupiter.api.Assertions.assertThrows(
        java.net.URISyntaxException.class,
        () -> protocol.parseUrl("ftp://host:9100/metrics")
    );
  }
}
