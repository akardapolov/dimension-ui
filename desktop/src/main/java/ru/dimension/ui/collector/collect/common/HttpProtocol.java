/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package ru.dimension.ui.collector.collect.common;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class HttpProtocol {

  private String host;
  private Integer port;
  private String url;
  @Builder.Default
  private String ssl = "false";
  private String method;
  @ToString.Exclude
  private Map<String, String> headers;
  @ToString.Exclude
  private String payload;
  private Authorization authorization;
  private String parseType;
  private String parseScript;
  private String keyword;
  private List<String> successCodes;

  @Builder.Default
  @ToString.Exclude
  private List<Map.Entry<String, String>> params = new ArrayList<>();

  @Data
  @Builder
  @AllArgsConstructor
  @NoArgsConstructor
  public static class Authorization {

    private String type;
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private String bearerTokenToken;
    private String basicAuthUsername;
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private String basicAuthPassword;
    private String digestAuthUsername;
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private String digestAuthPassword;
  }

  public void parseUrl(String urlString) throws URISyntaxException {
    if (urlString == null || urlString.isBlank()) {
      throw new URISyntaxException("Url string must not be blank", urlString, 0);
    }

    URI uri = new URI(urlString);

    String scheme = uri.getScheme();
    if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
      throw new URISyntaxException("Url must use http or https scheme, got: " + scheme, urlString, 0);
    }

    if (uri.getHost() == null) {
      throw new URISyntaxException("Url must contain a scheme and a host: " + urlString, urlString, 0);
    }

    if (uri.getUserInfo() != null) {
      throw new URISyntaxException("Url must not contain user info (user:pass@); use the dedicated authentication fields instead: " + urlString, urlString, 0);
    }

    String host = uri.getHost();
    if (host != null && host.startsWith("[") && host.endsWith("]")) {
      host = host.substring(1, host.length() - 1);
    }
    this.host = host;
    this.port = uri.getPort() != -1 ? uri.getPort() : null;
    this.ssl = "https".equalsIgnoreCase(scheme) ? "true" : "false";
    this.url = uri.getRawPath() != null ? uri.getRawPath() : "";

    params.clear();
    String query = uri.getRawQuery();
    if (query != null && !query.isEmpty()) {
      parseQueryParams(query);
    }
  }

  private void parseQueryParams(String query) {
    String[] pairs = query.split("&");
    for (String pair : pairs) {
      if (pair.isEmpty()) {
        continue;
      }
      int idx = pair.indexOf('=');
      if (idx != -1) {
        String key = decode(pair.substring(0, idx));
        String value = decode(pair.substring(idx + 1));
        params.add(new AbstractMap.SimpleImmutableEntry<>(key, value));
      } else {
        params.add(new AbstractMap.SimpleImmutableEntry<>(decode(pair), null));
      }
    }
  }

  private static String decode(String value) {
    try {
      return URLDecoder.decode(value, StandardCharsets.UTF_8);
    } catch (Exception e) {
      return value;
    }
  }
}

