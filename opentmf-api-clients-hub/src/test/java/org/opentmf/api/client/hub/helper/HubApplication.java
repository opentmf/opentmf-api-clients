package org.opentmf.api.client.hub.helper;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import org.opentmf.api.client.hub.config.ReactiveTmfHubAutoConfiguration;
import org.opentmf.api.client.hub.config.TmfHubAutoConfiguration;
import org.opentmf.client.common.model.ClientProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * An application with one configured endpoint, a {@code /hub} unless said otherwise. {@link IsolatedClasspath} loads this class on a
 * classpath of its own, so its methods take and return JDK types only.
 */
public final class HubApplication {

  private HubApplication() {}

  /** Every auto-configuration on the classpath, as in an adopter's application. */
  @EnableAutoConfiguration
  static class Full {}

  /** This module's auto-configurations only, over a reactive client the test supplies. */
  @Configuration(proxyBeanMethods = false)
  @ImportAutoConfiguration({TmfHubAutoConfiguration.class, ReactiveTmfHubAutoConfiguration.class})
  static class OverSuppliedReactiveClient {

    @Bean
    String opentmfHttpClientsStarter() {
      return "opentmfHttpClientsStarter";
    }

    @Bean
    WebClient defaultWebClient() {
      return WebClient.create();
    }

    @Bean
    MockTokenService defaultTokenService() {
      return new MockTokenService();
    }

    @Bean
    ClientProperties defaultClientProperties() {
      return new ClientProperties();
    }
  }

  /** Starts the application and returns the names of its hub client beans. */
  public static String[] hubBeans(String clientType) {
    return run(Full.class, clientType, "/hub");
  }

  /** As {@link #hubBeans}, with an endpoint that is not a hub. */
  public static String[] hubBeansWithoutHubEndpoint(String clientType) {
    return run(Full.class, clientType, "/product");
  }

  /** As {@link #hubBeans}, without the auto-configuration of opentmf-http-clients. */
  public static String[] hubBeansOverSuppliedReactiveClient() {
    return run(OverSuppliedReactiveClient.class, "netty", "/hub");
  }

  /**
   * Starts the application on the given properties and environment variables, and returns its
   * client beans: name to simple class name.
   */
  public static Map<String, String> clientBeans(
      Map<String, Object> properties, Map<String, Object> environment) {
    SpringApplication application = new SpringApplication(Full.class);
    application.setWebApplicationType(WebApplicationType.NONE);
    application.setDefaultProperties(properties);
    application.addInitializers(context -> context.getEnvironment().getPropertySources().addFirst(
        new SystemEnvironmentPropertySource("test-systemEnvironment", environment)));
    try (var context = application.run()) {
      Map<String, String> beans = new TreeMap<>();
      for (String name : context.getBeanDefinitionNames()) {
        if (name.endsWith("TmfClient") || name.endsWith("TmfHubClient")) {
          beans.put(name, context.getBean(name).getClass().getSimpleName());
        }
      }
      return beans;
    }
  }

  private static String[] run(Class<?> source, String clientType, String endpointPath) {
    SpringApplication application = new SpringApplication(source);
    application.setWebApplicationType(WebApplicationType.NONE);
    application.setDefaultProperties(Map.of(
        "opentmf.http-clients.default.client-type", clientType,
        "opentmf.api-clients.catalog.client-ref", "default",
        "opentmf.api-clients.catalog.base-url", "http://localhost",
        "opentmf.api-clients.catalog.context-path", "",
        "opentmf.api-clients.catalog.endpoints.hub.path", endpointPath));
    try (var context = application.run()) {
      return Arrays.stream(context.getBeanDefinitionNames())
          .filter(name -> name.startsWith("catalog."))
          .sorted()
          .toArray(String[]::new);
    }
  }
}
