package org.opentmf.api.client.hub.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.opentmf.api.client.hub.helper.IsolatedClasspath;

/**
 * Starts a real application on the classpath of each set-up: the jar of the http-clients module
 * that the set-up does not bring is absent. Its one endpoint is a {@code /hub} unless said
 * otherwise.
 */
class HubApplicationStartIT {

  private static final String REST_MODULE = "opentmf-http-clients-rest";
  private static final String REACTIVE_MODULE = "opentmf-http-clients-reactive";
  private static final String GENERIC_REST = "opentmf-api-clients-rest";
  private static final String GENERIC_REACTIVE = "opentmf-api-clients-reactive";
  private static final String SYNC_HUB_BEAN = "catalog.hubTmfHubClient";
  private static final String REACTIVE_HUB_BEAN = "catalog.hubReactiveTmfHubClient";

  @Test
  void restAlone_startsWithTheSyncHubClient() throws Exception {
    try (var classpath = IsolatedClasspath.without(
        GENERIC_REST, GENERIC_REACTIVE, REACTIVE_MODULE, "spring-webflux")) {
      assertThat(classpath.hubApplication("hubBeans", "jdk")).containsExactly(SYNC_HUB_BEAN);
    }
  }

  @Test
  void restAlone_withoutAHubEndpoint_startsWithNoHubClient() throws Exception {
    try (var classpath = IsolatedClasspath.without(
        GENERIC_REST, GENERIC_REACTIVE, REACTIVE_MODULE, "spring-webflux")) {
      assertThat(classpath.hubApplication("hubBeansWithoutHubEndpoint", "jdk")).isEmpty();
    }
  }

  @Test
  void restWithWebFluxOnTheClasspath_startsWithTheSyncHubClient() throws Exception {
    try (var classpath = IsolatedClasspath.without(
        GENERIC_REST, GENERIC_REACTIVE, REACTIVE_MODULE)) {
      assertThat(classpath.classResource("org.opentmf.client.reactive.service.api.TokenService"))
          .isNull();
      assertThat(classpath.hubApplication("hubBeans", "jdk")).containsExactly(SYNC_HUB_BEAN);
    }
  }

  @Test
  void reactiveAlone_startsWithTheReactiveHubClient() throws Exception {
    try (var classpath = IsolatedClasspath.without(
        GENERIC_REST, GENERIC_REACTIVE, REST_MODULE)) {
      assertThat(classpath.classResource("org.opentmf.client.rest.service.api.SyncTokenService"))
          .isNull();
      assertThat(classpath.hubApplication("hubBeans", "netty")).containsExactly(REACTIVE_HUB_BEAN);
    }
  }

  @Test
  void reactiveAlone_overASuppliedClient_startsWithTheReactiveHubClient() throws Exception {
    try (var classpath = IsolatedClasspath.without(
        GENERIC_REST, GENERIC_REACTIVE, REST_MODULE)) {
      assertThat(classpath.hubApplication("hubBeansOverSuppliedReactiveClient"))
          .containsExactly(REACTIVE_HUB_BEAN);
    }
  }
}
