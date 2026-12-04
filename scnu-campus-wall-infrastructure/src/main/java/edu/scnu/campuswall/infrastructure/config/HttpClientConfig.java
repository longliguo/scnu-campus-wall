package edu.scnu.campuswall.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.net.http.HttpClient;
import java.time.Duration;

/** HTTP 连接配置；请求超时由各客户端设置。 */
@Configuration(proxyBeanMethods = false)
public class HttpClientConfig {
    @Bean
    public HttpClient auditHttpClient() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    @Bean
    public HttpClient elasticsearchHttpClient() {
        return HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3)).build();
    }

    @Bean
    public HttpClient minioHttpClient() {
        return HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(4)).build();
    }
}
