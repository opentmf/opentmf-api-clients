package org.opentmf.api.client.common.config;

import java.util.HashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.opentmf.client.common.model.ClientProperties;
import org.opentmf.client.common.model.ClientType;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.convert.support.GenericConversionService;
import org.springframework.core.env.Environment;

/**
 * The type of each http-client under {@code opentmf.http-clients}, which decides whether
 * opentmf-http-clients creates a {@code RestClient} or a {@code WebClient} for it, never both.
 *
 * <p>Internal: public only because the auto-configurations of the other modules use it. It reads
 * the configuration as opentmf-http-clients does, with Spring Boot's {@link Binder} on the
 * {@code opentmf} prefix and its {@link ClientProperties}, because those clients do not exist yet
 * when the bean definitions of this library are registered.
 */
public final class HttpClientTypes {

  private final HttpClients config;

  private HttpClientTypes(HttpClients config) {
    this.config = config;
  }

  /** Reads the types from the environment. */
  public static HttpClientTypes of(Environment env) {
    GenericConversionService conversionService = new GenericConversionService();
    conversionService.addConverter(String.class, ClientType.class, ClientType::fromString);
    Binder binder = new Binder(
        ConfigurationPropertySources.get(env),
        new PropertySourcesPlaceholdersResolver(env),
        conversionService);
    return new HttpClientTypes(
        binder.bind("opentmf", HttpClients.class).orElseGet(HttpClients::new));
  }

  /**
   * Whether a synchronous client may be registered for the client-ref: its http-client is
   * synchronous, or is not configured here, so that the application supplies it.
   */
  public boolean allowsSynchronous(String clientRef) {
    return !isConfigured(clientRef) || !typeOf(clientRef).isReactive();
  }

  /**
   * Whether a reactive client may be registered for the client-ref: its http-client is reactive,
   * or is not configured here, so that the application supplies it.
   */
  public boolean allowsReactive(String clientRef) {
    return !isConfigured(clientRef) || typeOf(clientRef).isReactive();
  }

  private boolean isConfigured(String clientRef) {
    return config.getHttpClients().containsKey(clientRef);
  }

  private ClientType typeOf(String clientRef) {
    ClientType own = config.getHttpClients().get(clientRef).getClientType();
    return own != null ? own : config.getClientType();
  }

  /**
   * The http-clients configuration. Each client binds as the whole {@link ClientProperties}: a
   * class with the type alone would leave out a client that sets only other properties.
   */
  @Getter
  @Setter
  static class HttpClients {
    private ClientType clientType = ClientType.JDK;
    private Map<String, ClientProperties> httpClients = new HashMap<>();
  }
}
