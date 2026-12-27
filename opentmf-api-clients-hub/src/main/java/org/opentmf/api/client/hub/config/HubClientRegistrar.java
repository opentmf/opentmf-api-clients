package org.opentmf.api.client.hub.config;

import java.util.function.BiPredicate;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.opentmf.api.client.common.config.HttpClientTypes;
import org.opentmf.api.client.common.config.TmfApiClientsConfig;
import org.opentmf.api.client.common.config.TmfApiClientsConfig.EndpointConfig;
import org.opentmf.api.client.common.config.TmfApiClientsConfig.ServerConfig;
import org.opentmf.api.client.common.util.TmfApiClientConstants;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

/**
 * Registers one hub-client bean definition for every configured endpoint whose path ends with
 * {@code /hub}: the one registration both {@link TmfHubAutoConfiguration} and
 * {@link ReactiveTmfHubAutoConfiguration} use, each with its own client type and bean-name suffix.
 */
@Slf4j
final class HubClientRegistrar {

  /** Creates the client of one hub endpoint from the beans of its server's client reference. */
  @FunctionalInterface
  interface ClientFactory<T> {
    T create(
        ConfigurableListableBeanFactory beanFactory,
        String clientRef,
        EndpointConfig endpointConfig,
        ServerConfig serverConfig);
  }

  private HubClientRegistrar() {}

  /**
   * A post-processor that registers, for each hub endpoint of {@code opentmf.api-clients}, a bean
   * named {@code <server>.<endpoint><beanSuffix>} of {@code clientType}, unless one of that name is
   * already registered or {@code allowed} says that the client-ref's http-client is of the other
   * type. The client is created lazily by {@code factory}, after the
   * {@code opentmfHttpClientsStarter} bean.
   */
  static <T> BeanDefinitionRegistryPostProcessor registrar(
      Environment env,
      Class<T> clientType,
      String beanSuffix,
      BiPredicate<HttpClientTypes, String> allowed,
      ClientFactory<T> factory) {
    return new BeanDefinitionRegistryPostProcessor() {

      @Override
      public void postProcessBeanDefinitionRegistry(@NonNull BeanDefinitionRegistry registry)
          throws BeansException {
        register(registry, env, clientType, beanSuffix, allowed, factory);
      }

      @Override
      public void postProcessBeanFactory(@NonNull ConfigurableListableBeanFactory beanFactory)
          throws BeansException {
        // no-op
      }
    };
  }

  private static <T> void register(
      BeanDefinitionRegistry registry,
      Environment env,
      Class<T> clientType,
      String beanSuffix,
      BiPredicate<HttpClientTypes, String> allowed,
      ClientFactory<T> factory) {
    TmfApiClientsConfig config = Binder.get(env)
        .bind("opentmf", TmfApiClientsConfig.class)
        .orElse(new TmfApiClientsConfig());

    if (config.getApiClients() == null || config.getApiClients().isEmpty()) {
      return;
    }

    HttpClientTypes clientTypes = HttpClientTypes.of(env);
    config.getApiClients().forEach((serverName, serverConfig) ->
        serverConfig.getEndpoints().forEach((endpointName, endpointConfig) -> {
          if (!endpointConfig.getPath().endsWith(TmfApiClientConstants.HUB_ENDPOINT_SUFFIX)) {
            return;
          }

          String clientRef = serverConfig.getClientRef();
          if (!allowed.test(clientTypes, clientRef)) {
            log.debug("Skipping {} bean for '{}.{}': client '{}' is of the other type.",
                beanSuffix, serverName, endpointName, clientRef);
            return;
          }

          String beanName = serverName + "." + endpointName + beanSuffix;
          if (registry.containsBeanDefinition(beanName)) {
            log.debug("Bean '{}' already registered, skipping.", beanName);
            return;
          }

          RootBeanDefinition bd = new RootBeanDefinition(clientType, () -> factory.create(
              (ConfigurableListableBeanFactory) registry, clientRef, endpointConfig, serverConfig));
          bd.setDependsOn("opentmfHttpClientsStarter");
          registry.registerBeanDefinition(beanName, bd);
          log.debug("Registered {} bean definition '{}'.", beanSuffix, beanName);
        }));
  }
}
