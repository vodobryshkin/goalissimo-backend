package ru.goalissimo.backend;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpClient;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

abstract class ImageHttpFixture {

    private final RestClient http;
    final JdbcClient jdbc;
    private final JwtAccessTokenIssuer issuer;

    ImageHttpFixture(int port, JdbcClient jdbc, JwtAccessTokenIssuer issuer) {
        this.http = RestClient.builder().baseUrl("http://localhost:" + port)
                .requestFactory(new JdkClientHttpRequestFactory(HttpClient.newHttpClient())).build();
        this.jdbc = jdbc;
        this.issuer = issuer;
    }

    long user() {
        return jdbc.sql("INSERT INTO users(username, password_hash) VALUES (?, 'unused') RETURNING user_id")
                .param(UUID.randomUUID().toString()).query(Long.class).single();
    }

    String bearer(long id, UserRole role) {
        return "Bearer " + issuer.issue(new UserLoginResult(id, "image-test", Set.of(role)));
    }

    static byte[] image(String format) throws IOException {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), format, output);
        return output.toByteArray();
    }

    ResponseEntity<byte[]> put(String path, String token, byte[] bytes) {
        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("file", new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return "upload.bin";
            }
        });
        return response(http.put().uri(path).header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.MULTIPART_FORM_DATA).body(parts));
    }

    ResponseEntity<byte[]> read(String path, String token) {
        return response(http.get().uri(path).header(HttpHeaders.AUTHORIZATION, token));
    }

    private static ResponseEntity<byte[]> response(RestClient.RequestHeadersSpec<?> request) {
        return request.exchange((sent, received) -> ResponseEntity.status(received.getStatusCode())
                .headers(received.getHeaders()).body(received.getBody().readAllBytes()));
    }
}
