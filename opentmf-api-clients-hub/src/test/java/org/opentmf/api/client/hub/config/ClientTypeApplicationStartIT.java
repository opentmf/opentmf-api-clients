package org.opentmf.api.client.hub.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.opentmf.api.client.hub.helper.IsolatedClasspath;

/**
 * Starts real applications and checks that each endpoint gets the client of its http-client's
 * type: opentmf-http-clients creates a {@code RestClient} or a {@code WebClient} per client,
 * never both.
 */
class ClientTypeApplicationStartIT {

  private static final Map<String, Object> NONE = Map.of();
  private static final Map<String, String> SYNC = Map.of(
      "catalog.productTmfClient", "GenericTmfClientImpl",
      "catalog.hubTmfHubClient", "TmfHubClientImpl");
  private static final Map<String, String> REACTIVE = Map.of(
      "catalog.productTmfClient", "GenericReactiveTmfClientImpl",
      "catalog.hubReactiveTmfHubClient", "ReactiveTmfHubClientImpl");

  /** A server with one ordinary and one hub endpoint, over the given http-client. */
  private static Map<String, Object> server(String name, String clientRef) {
    String prefix = "opentmf.api-clients." + name;
    Map<String, Object> properties = new HashMap<>();
    properties.put(prefix + ".client-ref", clientRef);
    properties.put(prefix + ".base-url", "http://localhost");
    properties.put(prefix + ".context-path", "");
    properties.put(prefix + ".endpoints.product.path", "/product");
    properties.put(prefix + ".endpoints.hub.path", "/hub");
    return properties;
  }

  private static Map<String, String> startWithBothModules(
      Map<String, Object> properties, Map<String, Object> environment) throws Exception {
    try (var classpath = IsolatedClasspath.without()) {
      return classpath.clientBeans(properties, environment);
    }
  }

  @Test
  void both_synchronousClient() throws Exception {
    Map<String, Object> properties = server("catalog", "default");
    properties.put("opentmf.http-clients.default.client-type", "jdk");

    assertThat(startWithBothModules(properties, NONE)).isEqualTo(SYNC);
  }

  @Test
  void both_synchronousClient_withoutAHubEndpoint() throws Exception {
    Map<String, Object> properties = server("catalog", "default");
    properties.remove("opentmf.api-clients.catalog.endpoints.hub.path");
    properties.put("opentmf.http-clients.default.client-type", "jdk");

    assertThat(startWithBothModules(properties, NONE))
        .isEqualTo(Map.of("catalog.productTmfClient", "GenericTmfClientImpl"));
  }

  @Test
  void both_clientWithOtherPropertiesOnly_hasTheDefaultType() throws Exception {
    Map<String, Object> properties = server("catalog", "default");
    properties.put("opentmf.http-clients.default.num-retries", "1");

    assertThat(startWithBothModules(properties, NONE)).isEqualTo(SYNC);
  }

  @Test
  void both_reactiveClient() throws Exception {
    Map<String, Object> properties = server("catalog", "default");
    properties.put("opentmf.http-clients.default.client-type", "netty");

    assertThat(startWithBothModules(properties, NONE)).isEqualTo(REACTIVE);
  }

  @Test
  void both_alias() throws Exception {
    Map<String, Object> properties = server("catalog", "default");
    properties.put("opentmf.http-clients.default.client-type", "reactive");

    assertThat(startWithBothModules(properties, NONE)).isEqualTo(REACTIVE);
  }

  @Test
  void both_globalClientType() throws Exception {
    Map<String, Object> properties = server("catalog", "default");
    properties.put("opentmf.client-type", "netty");
    properties.put("opentmf.http-clients.default.num-retries", "1");

    assertThat(startWithBothModules(properties, NONE)).isEqualTo(REACTIVE);
  }

  @Test
  void both_typeOfAClientWithCapitals_fromAnEnvironmentVariable() throws Exception {
    Map<String, Object> properties = server("catalog", "slowBackend");
    properties.put("opentmf.http-clients.slowBackend.client-type", "jdk");

    assertThat(startWithBothModules(properties,
        Map.of("OPENTMF_HTTPCLIENTS_SLOWBACKEND_CLIENTTYPE", "netty"))).isEqualTo(REACTIVE);
  }

  @Test
  void both_typeOfAClientWithADash_fromAnEnvironmentVariable() throws Exception {
    Map<String, Object> properties = server("catalog", "slow-backend");
    properties.put("opentmf.http-clients.slow-backend.client-type", "jdk");

    assertThat(startWithBothModules(properties,
        Map.of("OPENTMF_HTTPCLIENTS_SLOWBACKEND_CLIENTTYPE", "netty"))).isEqualTo(REACTIVE);
  }

  @Test
  void both_oneClientOfEachTypeSideBySide() throws Exception {
    Map<String, Object> properties = server("catalog", "slow-backend");
    properties.putAll(server("order", "stream"));
    properties.put("opentmf.http-clients.slow-backend.client-type", "jdk");
    properties.put("opentmf.http-clients.stream.client-type", "netty");

    assertThat(startWithBothModules(properties, NONE)).isEqualTo(Map.of(
        "catalog.productTmfClient", "GenericTmfClientImpl",
        "catalog.hubTmfHubClient", "TmfHubClientImpl",
        "order.productTmfClient", "GenericReactiveTmfClientImpl",
        "order.hubReactiveTmfHubClient", "ReactiveTmfHubClientImpl"));
  }

  @Test
  void restOnly_withoutAClientType_andWithoutAHubEndpoint() throws Exception {
    Map<String, Object> properties = server("catalog", "default");
    properties.remove("opentmf.api-clients.catalog.endpoints.hub.path");
    properties.put("opentmf.http-clients.default.num-retries", "1");

    try (var classpath = IsolatedClasspath.without(
        "opentmf-api-clients-reactive", "opentmf-http-clients-reactive", "spring-webflux")) {
      assertThat(classpath.clientBeans(properties, NONE))
          .isEqualTo(Map.of("catalog.productTmfClient", "GenericTmfClientImpl"));
    }
  }

  @Test
  void restOnly_withoutAClientType() throws Exception {
    Map<String, Object> properties = server("catalog", "default");
    properties.put("opentmf.http-clients.default.num-retries", "1");

    try (var classpath = IsolatedClasspath.without(
        "opentmf-api-clients-reactive", "opentmf-http-clients-reactive", "spring-webflux")) {
      assertThat(classpath.clientBeans(properties, NONE)).isEqualTo(SYNC);
    }
  }
}
