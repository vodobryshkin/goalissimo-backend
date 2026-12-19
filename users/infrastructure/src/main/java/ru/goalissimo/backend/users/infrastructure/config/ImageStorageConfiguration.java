package ru.goalissimo.backend.users.infrastructure.config;

import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.users.application.port.in.ImageOperations;
import ru.goalissimo.backend.users.application.port.out.ImageLinks;
import ru.goalissimo.backend.users.application.port.out.ImageStore;
import ru.goalissimo.backend.users.application.usecase.ImageService;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration(proxyBeanMethods = false)
class ImageStorageConfiguration {

    @Bean
    ImageOperations imageOperations(ImageLinks links, ImageStore store) {
        return new ImageService(links, store);
    }

    @Bean
    S3Client imageClient(
            @Value("${goalissimo.images.endpoint:http://localhost:8333}") URI endpoint,
            @Value("${goalissimo.images.region:us-east-1}") String region,
            @Value("${goalissimo.images.access-key:}") String access,
            @Value("${goalissimo.images.secret-key:}") String secret
    ) {
        return S3Client.builder().endpointOverride(endpoint).region(Region.of(region))
                .forcePathStyle(true)
                .credentialsProvider(() -> {
                    if (access.isBlank() || secret.isBlank()) {
                        throw SdkClientException.create("IMAGE_STORAGE_CREDENTIALS_MISSING");
                    }
                    return AwsBasicCredentials.create(access, secret);
                })
                .httpClientBuilder(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(2))
                        .socketTimeout(Duration.ofSeconds(5)))
                .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(10)))
                .build();
    }
}
