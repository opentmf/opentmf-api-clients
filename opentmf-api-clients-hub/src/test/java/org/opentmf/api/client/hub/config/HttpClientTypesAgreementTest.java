package org.opentmf.api.client.hub.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.opentmf.api.client.common.config.HttpClientTypes;
import org.opentmf.client.common.model.ClientType;
import org.opentmf.client.starter.OpentmfHttpClientsAutoConfiguration;
import org.opentmf.client.starter.OpentmfHttpClientsConfig;
import org.opentmf.client.starter.StringToClientTypeConverter;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.webclient.autoconfigure.WebClientAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * {@link HttpClientTypes} reads the types before the http-clients exist, so it has its own default
 * and converter. These tests compare it with what opentmf-http-clients itself bound and created,
 * so that they fail when a later release of it changes its default or how it reads a type.
 */
class HttpClientTypesAgreementTest {

  private static final String CLIENT = "opentmf.http-clients.default.";

  private final ApplicationContextRunner runner = new ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(
          WebClientAutoConfiguration.class, OpentmfHttpClientsAutoConfiguration.class));

  static Stream<String> types() {
    return Stream.concat(
        Arrays.stream(ClientType.values())
            .filter(type -> type != ClientType.APACHE)
            .map(ClientType::name),
        Stream.of("jdk", "netty", "rest", "servlet", "reactive", " Netty "));
  }

  @ParameterizedTest
  @MethodSource("types")
  void ownType(String type) {
    assertAgreement(CLIENT + "client-type=" + type);
  }

  @ParameterizedTest
  @MethodSource("types")
  void globalType(String type) {
    assertAgreement("opentmf.client-type=" + type, CLIENT + "num-retries=1");
  }

  @ParameterizedTest
  @MethodSource("types")
  void ownTypeOverTheGlobalOne(String type) {
    assertAgreement("opentmf.client-type=" + type, CLIENT + "client-type=jdk");
    assertAgreement("opentmf.client-type=" + type, CLIENT + "client-type=netty");
  }

  @Test
  void defaultType() {
    assertAgreement(CLIENT + "num-retries=1");
  }

  /** Only bound, not created: a client of this type needs Apache's library on the classpath. */
  @ParameterizedTest
  @ValueSource(strings = {"opentmf.client-type=apache", CLIENT + "client-type=apache"})
  void apacheType(String property) {
    new ApplicationContextRunner()
        .withUserConfiguration(BoundConfiguration.class)
        .withPropertyValues(CLIENT + "num-retries=1", property)
        .run(context -> assertSameType(context, isReactive(context)));
  }

  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties(OpentmfHttpClientsConfig.class)
  @Import(StringToClientTypeConverter.class)
  static class BoundConfiguration {
  }

  private void assertAgreement(String... properties) {
    runner.withPropertyValues(properties).run(context -> {
      boolean reactive = isReactive(context);
      assertThat(context.containsBean("defaultWebClient")).isEqualTo(reactive);
      assertThat(context.containsBean("defaultRestClient")).isEqualTo(!reactive);
      assertSameType(context, reactive);
    });
  }

  private static boolean isReactive(AssertableApplicationContext context) {
    assertThat(context).hasNotFailed();
    OpentmfHttpClientsConfig config = context.getBean(OpentmfHttpClientsConfig.class);
    return config.resolveClientType(config.getHttpClients().get("default")).isReactive();
  }

  private static void assertSameType(AssertableApplicationContext context, boolean reactive) {
    HttpClientTypes types = HttpClientTypes.of(context.getEnvironment());

    assertThat(types.allowsReactive("default")).isEqualTo(reactive);
    assertThat(types.allowsSynchronous("default")).isEqualTo(!reactive);
  }
}
