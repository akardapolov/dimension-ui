package ru.dimension.ui.collector.http;

import static org.apache.hc.client5.http.auth.StandardAuthScheme.BASIC;

import java.io.IOException;
import java.io.InputStream;
import java.net.SocketTimeoutException;
import java.net.URISyntaxException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.extern.log4j.Log4j2;
import org.apache.hc.client5.http.ClientProtocolException;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpHeaders;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.io.support.ClassicRequestBuilder;
import org.apache.hc.core5.net.URIBuilder;
import ru.dimension.ui.collector.collect.CollectorConstants;
import ru.dimension.ui.collector.collect.common.CommonHttpClient;
import ru.dimension.ui.collector.collect.common.HttpProtocol;
import ru.dimension.ui.collector.collect.utils.CommonUtil;
import ru.dimension.ui.collector.collect.utils.IpDomainUtil;

@Log4j2
@Singleton
public class HttpResponseFetcherImpl implements HttpResponseFetcher {

  private static final Set<Integer> defaultSuccessStatusCodes = Stream.of(
      HttpStatus.SC_OK,
      HttpStatus.SC_CREATED,
      HttpStatus.SC_ACCEPTED
  ).collect(Collectors.toSet());

  private static final long MAX_RESPONSE_BODY_SIZE = 1024L * 1024L * 10;

  private static final String USER_AGENT = "DimensionUICollector/" + resolveVersion();

  private static final Set<String> warnedPlainHttpAuth = ConcurrentHashMap.newKeySet();

  private static String resolveVersion() {
    Package pkg = HttpResponseFetcherImpl.class.getPackage();
    if (pkg != null) {
      String version = pkg.getSpecificationVersion() != null ? pkg.getSpecificationVersion() : pkg.getImplementationVersion();
      if (version != null && !version.isBlank()) {
        return version;
      }
    }
    return "unknown";
  }

  @Inject
  public HttpResponseFetcherImpl() {
  }

  @Override
  public String fetchResponse(HttpProtocol httpProtocol) throws IOException {
    ClassicHttpRequest request = createHttpRequest(httpProtocol);

    HttpHost target = new HttpHost(request.getScheme(), request.getAuthority());

    try (ClassicHttpResponse response = CommonHttpClient.getHttpClient().executeOpen(target, request, null)) {
      int statusCode = response.getCode();
      log.debug("http response status: {}", statusCode);

      if (!checkSuccessInvoke(httpProtocol, statusCode)) {
        throw new IOException("Unsupported status code: " + statusCode);
      }

      if (response.getEntity() == null) {
        throw new IOException("HTTP response has no entity (status " + statusCode + ")");
      }

      InputStream entity = response.getEntity().getContent();
      if (entity == null) {
        throw new IOException("HTTP response entity stream is null (status " + statusCode + ")");
      }

      byte[] body = entity.readNBytes((int) MAX_RESPONSE_BODY_SIZE + 1);
      if (body.length > MAX_RESPONSE_BODY_SIZE) {
        throw new IOException("HTTP response body exceeds maximum size of " + MAX_RESPONSE_BODY_SIZE + " bytes");
      }

      Charset charset = getCharset(response);
      return new String(body, charset);
    } catch (ClientProtocolException e1) {
      log.debug("Client Protocol Exception: {}", e1.getMessage());
      throw new IOException("Client protocol error: " + CommonUtil.getMessageFromThrowable(e1), e1);
    } catch (SocketTimeoutException e2) {
      log.debug("Socket Timeout: {}", e2.getMessage());
      throw new IOException("Socket timeout: " + CommonUtil.getMessageFromThrowable(e2), e2);
    } catch (IOException e4) {
      log.debug("IO Exception: {}", e4.getMessage());
      throw e4;
    } catch (Exception e) {
      log.debug("Unexpected Exception: {}", e.getMessage());
      throw new IOException("Unexpected error during HTTP fetch: " + CommonUtil.getMessageFromThrowable(e), e);
    }
  }

  private Charset getCharset(ClassicHttpResponse response) {
    HttpEntity entity = response.getEntity();
    if (entity != null) {
      try {
        ContentType contentType = ContentType.parseLenient(entity.getContentType());
        if (contentType != null && contentType.getCharset() != null) {
          return contentType.getCharset();
        }
      } catch (RuntimeException ignored) {
      }
    }
    return StandardCharsets.UTF_8;
  }

  private boolean checkSuccessInvoke(HttpProtocol httpProtocol, int statusCode) {
    List<String> successCodes = httpProtocol.getSuccessCodes();
    Set<Integer> successCodeSet = successCodes != null
        ? successCodes.stream()
        .map(code -> {
          try {
            return Integer.valueOf(code);
          } catch (Exception ignored) {
            return null;
          }
        })
        .filter(Objects::nonNull)
        .collect(Collectors.toSet())
        : defaultSuccessStatusCodes;

    if (successCodeSet.isEmpty()) {
      successCodeSet = defaultSuccessStatusCodes;
    }
    return successCodeSet.contains(statusCode);
  }

  private int resolvePort(HttpProtocol httpProtocol) {
    if (httpProtocol.getPort() != null) {
      return httpProtocol.getPort();
    }
    return Boolean.parseBoolean(httpProtocol.getSsl()) ? 443 : 80;
  }

  public ClassicHttpRequest createHttpRequest(HttpProtocol httpProtocol) throws IOException {
    String uri = httpProtocol.getUrl() != null ? httpProtocol.getUrl() : "/";
    String fullUri = buildUri(httpProtocol, uri);

    ClassicRequestBuilder requestBuilder =
        ClassicRequestBuilder.create(resolveMethod(httpProtocol))
            .setUri(fullUri);

    requestBuilder.addHeader(HttpHeaders.USER_AGENT, USER_AGENT);

    Map<String, String> headers = httpProtocol.getHeaders();
    boolean userSetAccept = false;
    if (headers != null) {
      for (Map.Entry<String, String> entry : headers.entrySet()) {
        String key = entry.getKey();
        String val = entry.getValue();
        if (!CommonUtil.isNullOrBlank(val)) {
          requestBuilder.addHeader(key, val);
          if (HttpHeaders.ACCEPT.equalsIgnoreCase(key)) {
            userSetAccept = true;
          }
        }
      }
    }

    if (!userSetAccept) {
      String parseType = Objects.requireNonNullElse(httpProtocol.getParseType(), "");
      switch (parseType) {
        case CollectorConstants.PARSE_DEFAULT, CollectorConstants.PARSE_JSON_PATH ->
            requestBuilder.addHeader(HttpHeaders.ACCEPT, "application/json");
        case CollectorConstants.PARSE_XML_PATH ->
            requestBuilder.addHeader(HttpHeaders.ACCEPT, "text/xml,application/xml");
        default ->
            requestBuilder.addHeader(HttpHeaders.ACCEPT, "*/*");
      }
    }

    HttpProtocol.Authorization authorization = httpProtocol.getAuthorization();
    if (authorization != null) {
      String authHeader = null;

      if (authorization.getType() != null) {
        switch (authorization.getType()) {
          case CollectorConstants.BEARER_TOKEN -> {
            if (!CommonUtil.isNullOrBlank(authorization.getBearerTokenToken())) {
              authHeader = CollectorConstants.BEARER + " " + authorization.getBearerTokenToken();
            }
          }
          case CollectorConstants.BASIC_AUTH -> {
            if (!CommonUtil.isNullOrBlank(authorization.getBasicAuthUsername())
                && !CommonUtil.isNullOrBlank(authorization.getBasicAuthPassword())) {
              String authStr = authorization.getBasicAuthUsername() + ":" + authorization.getBasicAuthPassword();
              String encodedAuth = new String(java.util.Base64.getEncoder().encode(authStr.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8);
              authHeader = BASIC + " " + encodedAuth;
              if (!Boolean.parseBoolean(httpProtocol.getSsl())) {
                String authKey = (httpProtocol.getHost() == null ? "" : httpProtocol.getHost())
                    + ":" + httpProtocol.getPort()
                    + ":" + (httpProtocol.getUrl() == null ? "" : httpProtocol.getUrl());
                if (warnedPlainHttpAuth.add(authKey)) {
                  log.warn("Basic auth is sent over plain http for {}, credentials are not encrypted", authKey);
                }
              }
            } else {
              log.warn("Basic auth: username or password is blank, authorization header not sent");
            }
          }
          default -> log.warn("Unsupported authorization type: {}", authorization.getType());
        }
      }

      if (!CommonUtil.isNullOrBlank(authHeader)) {
        requestBuilder.addHeader(HttpHeaders.AUTHORIZATION, authHeader);
      }
    }

    if (!CommonUtil.isNullOrBlank(httpProtocol.getPayload())) {
      requestBuilder.setEntity(new StringEntity(httpProtocol.getPayload(), ContentType.APPLICATION_JSON));
    }

    try {
      return requestBuilder.build();
    } catch (IllegalStateException e) {
      log.error("Could not build http request", e);
      throw new IOException("Could not build http request", e);
    }
  }

  private String buildBaseUri(HttpProtocol httpProtocol, String path) {
    int port = resolvePort(httpProtocol);
    String host = httpProtocol.getHost();
    boolean isIpv6 = IpDomainUtil.isIpv6(host);
    return isIpv6 ? "[" + host + "]:" + port + path : host + ":" + port + path;
  }

  private String buildUri(HttpProtocol httpProtocol, String path) throws IOException {
    String baseUri = buildBaseUri(httpProtocol, path);
    boolean ssl = Boolean.parseBoolean(httpProtocol.getSsl());
    String uri = ssl ? CollectorConstants.HTTPS_HEADER + baseUri : CollectorConstants.HTTP_HEADER + baseUri;

    List<Map.Entry<String, String>> params = httpProtocol.getParams();
    if (params != null && !params.isEmpty()) {
      URIBuilder builder;
      try {
        builder = new URIBuilder(uri);
      } catch (URISyntaxException e) {
        throw new IOException("Invalid URI: " + uri, e);
      }
      for (Map.Entry<String, String> param : params) {
        builder.addParameter(param.getKey(), param.getValue());
      }
      try {
        uri = builder.build().toString();
      } catch (URISyntaxException e) {
        throw new IOException("Invalid URI: " + uri, e);
      }
    }
    return uri;
  }

  private String resolveMethod(HttpProtocol httpProtocol) {
    String method = httpProtocol.getMethod();
    if (CommonUtil.isNullOrBlank(method)) {
      return "GET";
    }
    return method.toUpperCase(java.util.Locale.ROOT);
  }
}