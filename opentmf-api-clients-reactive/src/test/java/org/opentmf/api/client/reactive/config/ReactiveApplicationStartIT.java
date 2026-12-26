package org.opentmf.api.client.reactive.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opentmf.api.client.reactive.api.GenericReactiveTmfClient;
import org.opentmf.api.client.reactive.helper.MockServerUtils;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.util.ClassUtils;

/**
 * Starts a real application with this module alone, the README's reactive set-up: the test classpath
 * has no {@code opentmf-http-clients-rest}, as an adopter's has none.
 */
class ReactiveApplicationStartIT {

  /** A type of the http-clients module this set-up does not bring. */
  private static final String REST_MODULE_TYPE =
      "org.opentmf.client.rest.service.api.SyncTokenService";

  @EnableAutoConfiguration
  static class Application {}

  private String path;

  @BeforeAll
  static void startServer() {
    MockServerUtils.startMockServer();
  }

  @AfterAll
  static void stopServer() {
    MockServerUtils.stopMockServer();
  }

  @BeforeEach
  void setUp() {
    MockServerUtils.resetMockServer();
    path = MockServerUtils.randomPath();
    MockServerUtils.setUpDynamicPostCallback(path);
  }

  @Test
  void applicationStarts_andItsClientMakesACall() {
    ClassLoader classLoader = getClass().getClassLoader();
    assertThat(ClassUtils.isPresent(REST_MODULE_TYPE, classLoader)).isFalse();
    assertThat(classLoader.getResource(
        ClassUtils.convertClassNameToResourcePath(REST_MODULE_TYPE) + ".class")).isNull();

    Map<String, Object> properties = new LinkedHashMap<>();
    properties.put("opentmf.http-clients.default.client-type", "netty");
    properties.put("opentmf.api-clients.catalog.client-ref", "default");
    properties.put("opentmf.api-clients.catalog.base-url", MockServerUtils.getBaseUrl());
    properties.put("opentmf.api-clients.catalog.context-path", "");
    properties.put("opentmf.api-clients.catalog.endpoints.product.path", path);

    SpringApplication application = new SpringApplication(Application.class);
    application.setWebApplicationType(WebApplicationType.NONE);
    application.setDefaultProperties(properties);

    try (var context = application.run()) {
      GenericReactiveTmfClient client =
          context.getBean("catalog.productTmfClient", GenericReactiveTmfClient.class);

      Map<?, ?> created = client.post(Map.of("name", "phone"), Map.class).block();

      assertThat(created.get("name")).isEqualTo("phone");
      assertThat(created.get("id")).isNotNull();
    }
  }
}
