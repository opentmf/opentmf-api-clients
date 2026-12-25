package org.opentmf.api.client.hub.config;

import static org.opentmf.client.common.util.TokenUtil.CLIENT_PROPERTIES;
import static org.opentmf.client.common.util.TokenUtil.REST_CLIENT;
import static org.opentmf.client.common.util.TokenUtil.TOKEN_SERVICE;

import org.opentmf.api.client.common.config.HttpClientTypes;
import org.opentmf.api.client.hub.api.TmfHubClient;
import org.opentmf.api.client.hub.impl.TmfHubClientImpl;
import org.opentmf.client.common.model.ClientProperties;
import org.opentmf.client.rest.service.api.SyncTokenService;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.web.client.RestClient;

/**
 * Auto-configuration that registers {@link TmfHubClient} beans for every configured endpoint whose
 * path ends with {@code /hub}. Uses a static {@link BeanDefinitionRegistryPostProcessor} to ensure
 * bean definitions are registered before component-scanned beans are created.
 *
 * <p>Only active when {@link RestClient} and the {@code opentmf-http-clients-rest} module are on the
 * classpath: a reactive-only application has the first, from {@code spring-web}, without the second.
 */
@AutoConfiguration
@ConditionalOnClass(name = {
    "org.springframework.web.client.RestClient",
    "org.opentmf.client.rest.service.api.SyncTokenService"})
public class TmfHubAutoConfiguration {

  private TmfHubAutoConfiguration() {}

  @Bean
  public static BeanDefinitionRegistryPostProcessor tmfHubClientBeanRegistrar(Environment env) {
    return HubClientRegistrar.registrar(
        env, TmfHubClientImpl.class, "TmfHubClient", HttpClientTypes::allowsSynchronous,
        (bf, clientRef, endpointConfig, serverConfig) -> new TmfHubClientImpl(
            endpointConfig,
            serverConfig,
            bf.getBean(clientRef + REST_CLIENT, RestClient.class),
            bf.getBean(clientRef + TOKEN_SERVICE, SyncTokenService.class),
            bf.getBean(clientRef + CLIENT_PROPERTIES, ClientProperties.class)));
  }
}
