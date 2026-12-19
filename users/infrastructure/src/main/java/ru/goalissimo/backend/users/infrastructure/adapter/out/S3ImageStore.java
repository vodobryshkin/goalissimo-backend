package ru.goalissimo.backend.users.infrastructure.adapter.out;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ru.goalissimo.backend.users.application.port.out.ImageStore;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

@Component
class S3ImageStore implements ImageStore {

    private final S3Client client;
    private final String bucket;

    S3ImageStore(S3Client client,
            @Value("${goalissimo.images.bucket:goalissimo-images}") String bucket) {
        this.client = client;
        this.bucket = bucket;
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        client.putObject(request -> request.bucket(bucket).key(key).contentType(contentType),
                RequestBody.fromBytes(bytes));
    }

    @Override
    public byte[] read(String key) {
        return client.getObjectAsBytes(request -> request.bucket(bucket).key(key)).asByteArray();
    }
}
