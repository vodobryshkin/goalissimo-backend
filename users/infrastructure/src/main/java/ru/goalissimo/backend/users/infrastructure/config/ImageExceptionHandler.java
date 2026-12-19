package ru.goalissimo.backend.users.infrastructure.config;

import java.io.IOException;
import java.util.NoSuchElementException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import ru.goalissimo.backend.users.infrastructure.adapter.in.ImageController;
import software.amazon.awssdk.core.exception.SdkException;

@RestControllerAdvice(assignableTypes = ImageController.class)
class ImageExceptionHandler {

    @ExceptionHandler(SdkException.class)
    ProblemDetail storageFailure() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "IMAGE_STORAGE_UNAVAILABLE");
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ProblemDetail databaseFailure() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "IMAGE_REFERENCE_UNAVAILABLE");
    }

    @ExceptionHandler({NoSuchElementException.class, EmptyResultDataAccessException.class})
    ProblemDetail missing() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "IMAGE_NOT_FOUND");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail oversized() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, "IMAGE_TOO_LARGE");
    }

    @ExceptionHandler(IOException.class)
    ProblemDetail unreadable() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "UNREADABLE_IMAGE");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalid(IllegalArgumentException exception) {
        return switch (exception.getMessage()) {
            case "IMAGE_TOO_LARGE", "IMAGE_DIMENSIONS_TOO_LARGE" -> oversized();
            case "UNSUPPORTED_IMAGE" -> ProblemDetail.forStatusAndDetail(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_IMAGE");
            default -> ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "INVALID_IMAGE");
        };
    }
}
