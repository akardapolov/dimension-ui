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

import javax.net.ssl.SSLContext;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.SSLConnectionSocketFactory;
import org.apache.hc.client5.http.ssl.HttpsSupport;
import org.apache.hc.core5.http.io.SocketConfig;
import org.apache.hc.core5.ssl.SSLContexts;
import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;

public class CommonHttpClient {

  private static final int MAX_TOTAL_CONNECTIONS = 200;
  private static final int MAX_PER_ROUTE_CONNECTIONS = 20;
  private static final int CONNECT_TIMEOUT = 4000;
  private static final int SOCKET_TIMEOUT = 60000;
  private static final int INACTIVITY_VALIDATED_TIME = 10000;
  private static final String[] SUPPORTED_SSL = {"TLSv1.2", "TLSv1.3"};

  private static volatile CloseableHttpClient httpClient;

  private static volatile PoolingHttpClientConnectionManager connectionManager;

  public static CloseableHttpClient getHttpClient() {
    if (httpClient == null) {
      synchronized (CommonHttpClient.class) {
        if (httpClient == null) {
          init();
        }
      }
    }
    return httpClient;
  }

  private static void init() {
    try {
      SSLContext sslContext = SSLContexts.createDefault();

      SSLConnectionSocketFactory sslFactory = new SSLConnectionSocketFactory(
          sslContext,
          SUPPORTED_SSL,
          null,
          HttpsSupport.getDefaultHostnameVerifier()
      );

      final ConnectionConfig connectionConfig = ConnectionConfig.custom()
          .setConnectTimeout(Timeout.ofMilliseconds(CONNECT_TIMEOUT))
          .setValidateAfterInactivity(TimeValue.ofMilliseconds(INACTIVITY_VALIDATED_TIME))
          .build();

      connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
          .setSSLSocketFactory(sslFactory)
          .setMaxConnTotal(MAX_TOTAL_CONNECTIONS)
          .setMaxConnPerRoute(MAX_PER_ROUTE_CONNECTIONS)
          .setDefaultSocketConfig(SocketConfig.custom()
                                      .setSoTimeout(Timeout.ofMilliseconds(SOCKET_TIMEOUT))
                                      .build())
          .setConnectionConfigResolver(route -> connectionConfig)
          .build();

      final RequestConfig requestConfig = RequestConfig.custom()
          .setResponseTimeout(Timeout.ofMilliseconds(SOCKET_TIMEOUT))
          .setConnectionRequestTimeout(Timeout.ofMilliseconds(CONNECT_TIMEOUT))
          .setRedirectsEnabled(false)
          .build();

      httpClient = HttpClients.custom()
          .setConnectionManager(connectionManager)
          .setDefaultRequestConfig(requestConfig)
          .evictExpiredConnections()
          .evictIdleConnections(TimeValue.ofSeconds(100))
          .build();
    } catch (Exception e) {
      throw new IllegalStateException("Failed to initialize HTTP client", e);
    }
  }

  public static void close() {
    synchronized (CommonHttpClient.class) {
      if (httpClient != null) {
        try {
          httpClient.close();
        } catch (Exception ignored) {
        }
        httpClient = null;
      }
      if (connectionManager != null) {
        try {
          connectionManager.close();
        } catch (Exception ignored) {
        }
        connectionManager = null;
      }
    }
  }

  public static void evictConnections() {
    PoolingHttpClientConnectionManager manager = connectionManager;
    if (manager != null) {
      manager.closeExpired();
      manager.closeIdle(TimeValue.ofSeconds(100));
    }
  }
}
