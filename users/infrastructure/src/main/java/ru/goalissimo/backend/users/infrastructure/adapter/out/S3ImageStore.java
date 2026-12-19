package ru.goalissimo.backend.users.infrastructure.adapter.out;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ru.goalissimo.backend.users.application.port.out.ImageStore;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

@Component
class S3ImageStore implements ImageStore {

    private static final Logger LOG = LoggerFactory.getLogger(S3ImageStore.class);
    private final S3Client client;
    private final String bucket;

    S3ImageStore(S3Client client,
            @Value("${goalissimo.images.bucket:goalissimo-images}") String bucket) {
        this.client = client;
        this.bucket = bucket;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void put(String key, byte[] bytes, String contentType) {
        client.putObject(request -> request.bucket(bucket).key(key).contentType(contentType),
                RequestBody.fromBytes(bytes));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public byte[] read(String key) {
        return client.getObjectAsBytes(request -> request.bucket(bucket).key(key)).asByteArray();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void discard(String key) {
        try {
            client.deleteObject(request -> request.bucket(bucket).key(key));
        } catch (SdkException e) {
            LOG.warn("IMAGE_CLEANUP_FAILED");
        }
    }
}
