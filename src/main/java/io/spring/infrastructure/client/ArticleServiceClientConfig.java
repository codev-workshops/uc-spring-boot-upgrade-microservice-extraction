package io.spring.infrastructure.client;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.channel.ChannelOption;
import io.spring.api.security.InternalApiTokenFilter;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.http.codec.json.Jackson2JsonDecoder;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

@Configuration
public class ArticleServiceClientConfig {
  public static final String ARTICLE_SERVICE_WEB_CLIENT = "articleServiceWebClient";

  @Bean(ARTICLE_SERVICE_WEB_CLIENT)
  public WebClient articleServiceWebClient(
      @Value("${services.articles.base-url}") String baseUrl,
      @Value("${services.articles.connect-timeout:1s}") Duration connectTimeout,
      @Value("${services.articles.response-timeout:3s}") Duration responseTimeout,
      @Value("${internal.token}") String internalToken) {
    return buildWebClient(baseUrl, connectTimeout, responseTimeout, internalToken);
  }

  public static WebClient buildWebClient(
      String baseUrl, Duration connectTimeout, Duration responseTimeout, String internalToken) {
    // The app's ObjectMapper unwraps root values for inbound REST payloads; internal DTOs do not.
    ObjectMapper mapper =
        new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    HttpClient httpClient =
        HttpClient.create()
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, (int) connectTimeout.toMillis())
            .responseTimeout(responseTimeout);
    return WebClient.builder()
        .baseUrl(baseUrl)
        .clientConnector(new ReactorClientHttpConnector(httpClient))
        .defaultHeader(InternalApiTokenFilter.HEADER, internalToken)
        .codecs(
            configurer ->
                configurer
                    .defaultCodecs()
                    .jackson2JsonDecoder(
                        new Jackson2JsonDecoder(mapper, MediaType.APPLICATION_JSON)))
        .build();
  }
}
