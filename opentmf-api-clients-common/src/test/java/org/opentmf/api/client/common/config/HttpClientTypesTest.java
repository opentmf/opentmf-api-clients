package org.opentmf.api.client.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

class HttpClientTypesTest {

  private final StandardEnvironment env = new StandardEnvironment();

  private HttpClientTypes types(Map<String, Object> properties) {
    env.getPropertySources().addLast(new MapPropertySource("test", properties));
    return HttpClientTypes.of(env);
  }

  private static void assertSynchronous(HttpClientTypes types, String clientRef) {
    assertThat(types.allowsSynchronous(clientRef)).isTrue();
    assertThat(types.allowsReactive(clientRef)).isFalse();
  }

  private static void assertReactive(HttpClientTypes types, String clientRef) {
    assertThat(types.allowsSynchronous(clientRef)).isFalse();
    assertThat(types.allowsReactive(clientRef)).isTrue();
  }

  @ParameterizedTest
  @CsvSource({"jdk", "apache", "APACHE", "rest", "servlet"})
  void synchronousTypes(String type) {
    assertSynchronous(types(Map.of("opentmf.http-clients.default.client-type", type)), "default");
  }

  @ParameterizedTest
  @CsvSource({"netty", "NETTY", "reactive"})
  void reactiveTypes(String type) {
    assertReactive(types(Map.of("opentmf.http-clients.default.client-type", type)), "default");
  }

  @Test
  void clientWithOtherPropertiesOnly_hasTheDefaultType() {
    assertSynchronous(types(Map.of("opentmf.http-clients.default.num-retries", "1")), "default");
  }

  @Test
  void globalType_appliesToAClientWithoutItsOwn() {
    HttpClientTypes types = types(Map.of(
        "opentmf.client-type", "reactive",
        "opentmf.http-clients.default.num-retries", "1",
        "opentmf.http-clients.other.client-type", "apache"));

    assertReactive(types, "default");
    assertSynchronous(types, "other");
  }

  @Test
  void placeholder_isResolved() {
    assertReactive(types(Map.of(
        "my.type", "netty",
        "opentmf.http-clients.default.client-type", "${my.type}")), "default");
  }

  @ParameterizedTest
  @CsvSource({
      "slowBackend, OPENTMF_HTTPCLIENTS_SLOWBACKEND_CLIENTTYPE",
      "slow-backend, OPENTMF_HTTPCLIENTS_SLOWBACKEND_CLIENTTYPE"})
  void environmentVariable_overridesTheTypeOfAClientWithCapitalsOrDashes(
      String clientRef, String variable) {
    env.getPropertySources().addFirst(new SystemEnvironmentPropertySource(
        "test-systemEnvironment", Map.of(variable, "netty")));

    assertReactive(
        types(Map.of("opentmf.http-clients." + clientRef + ".client-type", "jdk")), clientRef);
  }

  @Test
  void unconfiguredClient_allowsBoth() {
    HttpClientTypes types = types(Map.of("opentmf.http-clients.other.client-type", "netty"));

    assertThat(types.allowsSynchronous("default")).isTrue();
    assertThat(types.allowsReactive("default")).isTrue();
  }

  @Test
  void noHttpClientsAtAll_allowsBoth() {
    HttpClientTypes types = types(Map.of());

    assertThat(types.allowsSynchronous("default")).isTrue();
    assertThat(types.allowsReactive("default")).isTrue();
  }
}
