package org.opentmf.api.client.hub.config;

import static org.opentmf.client.common.util.TokenUtil.CLIENT_PROPERTIES;
import static org.opentmf.client.common.util.TokenUtil.TOKEN_SERVICE;
import static org.opentmf.client.common.util.TokenUtil.WEB_CLIENT;

import org.opentmf.api.client.common.config.HttpClientTypes;
import org.opentmf.api.client.hub.api.ReactiveTmfHubClient;
import org.opentmf.api.client.hub.impl.ReactiveTmfHubClientImpl;
import org.opentmf.client.common.model.ClientProperties;
import org.opentmf.client.reactive.service.api.TokenService;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Auto-configuration that registers {@link ReactiveTmfHubClient} beans for every configured
 * endpoint whose path ends with {@code /hub}. Uses a static {@link BeanDefinitionRegistryPostProcessor}.
 *
 * <p>Only active when {@link WebClient} and the {@code opentmf-http-clients-reactive} module are on
 * the classpath: a synchronous application can have {@code spring-webflux} without the second.
 */
@AutoConfiguration
@ConditionalOnClass(name = {
    "org.springframework.web.reactive.function.client.WebClient",
    "org.opentmf.client.reactive.service.api.TokenService"})
public class ReactiveTmfHubAutoConfiguration {

  private ReactiveTmfHubAutoConfiguration() {}

  @Bean
  public static BeanDefinitionRegistryPostProcessor reactiveTmfHubClientBeanRegistrar(
      Environment env) {
    return HubClientRegistrar.registrar(
        env, ReactiveTmfHubClientImpl.class, "ReactiveTmfHubClient",
        HttpClientTypes::allowsReactive,
        (bf, clientRef, endpointConfig, serverConfig) -> new ReactiveTmfHubClientImpl(
            endpointConfig,
            serverConfig,
            bf.getBean(clientRef + WEB_CLIENT, WebClient.class),
            bf.getBean(clientRef + TOKEN_SERVICE, TokenService.class),
            bf.getBean(clientRef + CLIENT_PROPERTIES, ClientProperties.class)));
  }
}
