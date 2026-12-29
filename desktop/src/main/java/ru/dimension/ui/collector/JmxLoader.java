package ru.dimension.ui.collector;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.management.remote.JMXConnector;
import javax.management.remote.JMXConnectorFactory;
import javax.management.remote.JMXServiceURL;
import javax.management.remote.rmi.RMIConnectorServer;
import javax.rmi.ssl.SslRMIClientSocketFactory;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.dimension.db.metadata.DataType;
import ru.dimension.db.model.profile.SProfile;
import ru.dimension.db.model.profile.cstype.CSType;
import ru.dimension.db.model.profile.cstype.CType;
import ru.dimension.db.model.profile.cstype.SType;
import ru.dimension.ui.collector.collect.common.JmxProtocol;
import ru.dimension.ui.model.info.ConnectionInfo;
import ru.dimension.ui.security.EncryptDecrypt;

public interface JmxLoader {

  static final Logger JMX_LOADER_LOG = LogManager.getLogger(JmxLoader.class);

  static final ExecutorService JMX_CONNECT_EXECUTOR = createJmxConnectExecutor();

  private static ExecutorService createJmxConnectExecutor() {
    System.getProperties().putIfAbsent("sun.rmi.transport.tcp.handshakeTimeout", "10000");
    System.getProperties().putIfAbsent("sun.rmi.transport.tcp.responseTimeout", "30000");
    System.getProperties().putIfAbsent("sun.rmi.transport.tcp.readTimeout", "30000");
    return new ThreadPoolExecutor(0, 16, 60, TimeUnit.SECONDS, new SynchronousQueue<>(), runnable -> {
      Thread t = new Thread(runnable, "jmx-connect");
      t.setDaemon(true);
      return t;
    });
  }

  int JMX_CONNECT_TIMEOUT_MS = 10000;

  String COLUMN_TIMESTAMP = "ID";

  String COLUMN_HEAP_USED = "heapUsed";
  String COLUMN_HEAP_COMMITTED = "heapCommitted";
  String COLUMN_HEAP_MAX = "heapMax";
  String COLUMN_NON_HEAP_USED = "nonHeapUsed";
  String COLUMN_NON_HEAP_COMMITTED = "nonHeapCommitted";
  String COLUMN_LOADED_CLASS_COUNT = "loadedClassCount";
  String COLUMN_TOTAL_LOADED_CLASS_COUNT = "totalLoadedClassCount";
  String COLUMN_UNLOADED_CLASS_COUNT = "unloadedClassCount";
  String COLUMN_GC_COUNT = "gcCount";
  String COLUMN_GC_TIME = "gcTime";

  List<String> JMX_COLUMNS = List.of(COLUMN_TIMESTAMP,
                                     COLUMN_HEAP_USED,
                                     COLUMN_HEAP_COMMITTED,
                                     COLUMN_HEAP_MAX,
                                     COLUMN_NON_HEAP_USED,
                                     COLUMN_NON_HEAP_COMMITTED,
                                     COLUMN_LOADED_CLASS_COUNT,
                                     COLUMN_TOTAL_LOADED_CLASS_COUNT,
                                     COLUMN_UNLOADED_CLASS_COUNT,
                                     COLUMN_GC_COUNT,
                                     COLUMN_GC_TIME);

  static void validateJmxServiceUrl(String url) {
    String lower = url.toLowerCase(Locale.ROOT);
    if (!lower.startsWith("service:jmx")) {
      return;
    }
    if (!lower.startsWith("service:jmx:rmi:")) {
      throw new IllegalArgumentException("Only service:jmx:rmi: urls are supported, got: " + url);
    }
    int jndi = lower.indexOf("/jndi/");
    if (jndi >= 0 && !lower.startsWith("rmi://", jndi + "/jndi/".length())) {
      throw new IllegalArgumentException("Only rmi:// JNDI transport is allowed (no ldap/iiop/dns), got: " + url);
    }
  }

  default JmxProtocol getJmxProtocol(ConnectionInfo connectionInfo,
                                     EncryptDecrypt encryptDecrypt) {
    String url = connectionInfo.getUrl() == null ? "" : connectionInfo.getUrl().trim();

    if (url.isEmpty()) {
      return JmxProtocol.builder()
          .local(true)
          .build();
    }

    boolean ssl = false;
    if (url.regionMatches(true, 0, "ssl://", 0, 6)) {
      ssl = true;
      url = url.substring(6).trim();
    }

    String password = connectionInfo.getPassword();
    if (password != null && !password.isEmpty()) {
      if (encryptDecrypt == null) {
        throw new IllegalStateException("EncryptDecrypt is required to decrypt the JMX password");
      }
      password = encryptDecrypt.decrypt(password);
    }

    validateJmxServiceUrl(url);

    if (url.startsWith("service:jmx")) {
      return JmxProtocol.builder()
          .local(false)
          .url(url)
          .username(connectionInfo.getUserName())
          .password(password)
          .ssl(ssl)
          .build();
    }

    int portIndex = url.lastIndexOf(':');
    if (portIndex <= 0 || portIndex == url.length() - 1) {
      throw new IllegalArgumentException("Invalid JMX url, expected host:port or service:jmx url: " + url);
    }

    int port;
    try {
      port = Integer.parseInt(url.substring(portIndex + 1));
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Invalid JMX port in url: " + url, e);
    }

    return JmxProtocol.builder()
        .local(false)
        .host(url.substring(0, portIndex))
        .port(port)
        .username(connectionInfo.getUserName())
        .password(password)
        .ssl(ssl)
        .build();
  }

  default JMXConnector connect(JmxProtocol protocol)
      throws IOException {
    return connect(protocol, JMX_CONNECT_TIMEOUT_MS);
  }

  default JMXConnector connect(JmxProtocol protocol, int connectTimeoutMs)
      throws IOException {
    JMXServiceURL serviceUrl = protocol.getUrl() != null && protocol.getUrl().startsWith("service:jmx")
        ? new JMXServiceURL(protocol.getUrl())
        : new JMXServiceURL("service:jmx:rmi:///jndi/rmi://" + protocol.getHost() + ":" + protocol.getPort() + "/jmxrmi");

    Map<String, Object> env = new HashMap<>();
    boolean hasCredentials = protocol.getUsername() != null && !protocol.getUsername().isEmpty()
        && protocol.getPassword() != null && !protocol.getPassword().isEmpty();
    if (hasCredentials && !protocol.isSsl()) {
      JMX_LOADER_LOG.warn("JMX credentials are sent over an unencrypted channel, use ssl:// prefix for SSL endpoint");
    }
    if (hasCredentials) {
      env.put(JMXConnector.CREDENTIALS, new String[]{protocol.getUsername(), protocol.getPassword()});
    }
    if (protocol.isSsl()) {
      SslRMIClientSocketFactory csf = new SslRMIClientSocketFactory();
      env.put("com.sun.jndi.rmi.factory.socket", csf);
      env.put(RMIConnectorServer.RMI_CLIENT_SOCKET_FACTORY_ATTRIBUTE, csf);
    }

    CompletableFuture<JMXConnector> result = new CompletableFuture<>();
    try {
      JMX_CONNECT_EXECUTOR.execute(() -> {
        try {
          JMXConnector connector = JMXConnectorFactory.connect(serviceUrl, env);
          if (!result.complete(connector)) {
            try {
              connector.close();
            } catch (IOException ignored) {
            }
          }
        } catch (Throwable t) {
          result.completeExceptionally(t);
        }
      });
    } catch (RejectedExecutionException e) {
      throw new IOException("Too many pending JMX connections", e);
    }
    try {
      return result.get(connectTimeoutMs, TimeUnit.MILLISECONDS);
    } catch (TimeoutException e) {
      abandon(result);
      throw new IOException("JMX connection timed out after " + connectTimeoutMs + " ms", e);
    } catch (ExecutionException e) {
      throw new IOException("JMX connection failed", e.getCause());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      abandon(result);
      throw new IOException("JMX connection interrupted", e);
    }
  }

  private static void abandon(CompletableFuture<JMXConnector> future) {
    if (future.cancel(false)) {
      return;
    }
    if (!future.isCompletedExceptionally()) {
      try {
        future.join().close();
      } catch (Exception ignored) {
      }
    }
  }

  default void fillSProfileJmx(SProfile sProfile) {
    Map<String, CSType> csTypeMap = new LinkedHashMap<>();

    for (String column : JMX_COLUMNS) {
      csTypeMap.put(column, CSType.builder()
          .isTimeStamp(COLUMN_TIMESTAMP.equals(column))
          .sType(SType.RAW)
          .cType(CType.LONG)
          .dType(DataType.LONG)
          .build());
    }

    sProfile.setCsTypeMap(csTypeMap);
  }
}
