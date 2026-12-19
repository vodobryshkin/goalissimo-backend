package ru.goalissimo.backend.users.infrastructure.adapter.in;

import jakarta.validation.constraints.Positive;
import java.io.IOException;
import java.net.URI;
import java.util.NoSuchElementException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import ru.goalissimo.backend.users.application.dto.ImageTarget;
import ru.goalissimo.backend.users.application.port.in.ImageOperations;

/**
 * Принимает изображения и выдаёт их владельцам по постоянной ссылке.
 */
@RestController
@RequiredArgsConstructor
public class ImageController {

    private static final String USER = "hasAuthority('ROLE_USER')";
    private static final String COACH = "hasAuthority('ROLE_COACH')";
    private static final String ID = "claims['user_id']";

    private final ImageOperations images;

    /**
     * Возвращает байты аватара (200), прежнюю ссылку (307) или 404 без изображения.
     *
     * @param userId пользователь из JWT с базовой ролью
     * @return ответ чтения либо 401 без JWT, 403 без роли, 503 при недоступности хранилища
     * @ignoreParams userId
     */
    @GetMapping("/api/v1/auth/me/avatar")
    @PreAuthorize(USER)
    public ResponseEntity<byte[]> avatar(@AuthenticationPrincipal(expression = ID) Number userId) {
        return read(new ImageTarget(userId.longValue()));
    }

    /**
     * Заменяет аватар. При ошибке загрузки или сохранения прежняя ссылка остаётся доступной.
     *
     * @param file PNG или JPEG до 1 МиБ и 4 194 304 пикселей
     * @param userId пользователь из JWT с базовой ролью
     * @return 204 с Location, 400 для пустого файла, 413 для превышения лимита,
     *         415 для неподдерживаемого файла, 401/403 при отказе в доступе или 503 при сбое
     * @throws IOException если multipart-файл нельзя прочитать
     * @ignoreParams userId
     */
    @PutMapping(value = "/api/v1/auth/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(USER)
    public ResponseEntity<Void> replaceAvatar(@RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal(expression = ID) Number userId) throws IOException {
        return replace(new ImageTarget(userId.longValue()), file);
    }

    /**
     * Возвращает логотип команды подтверждённому тренеру.
     *
     * @param teamId идентификатор команды
     * @param userId пользователь из JWT с ролью тренера
     * @return 200 с файлом, 307 со старой ссылкой, 404 без команды или изображения,
     *         400 при неверном ID, 401/403 при отказе в доступе или 503 при сбое хранилища
     * @ignoreParams userId
     */
    @GetMapping("/api/v1/teams/{teamId}/logo")
    @PreAuthorize(COACH)
    public ResponseEntity<byte[]> logo(@PathVariable("teamId") @Positive long teamId,
            @AuthenticationPrincipal(expression = ID) Number userId) {
        return read(new ImageTarget(userId.longValue(), teamId));
    }

    /**
     * Заменяет логотип команды подтверждённым тренером.
     *
     * @param teamId идентификатор команды
     * @param file PNG или JPEG до 1 МиБ и 4 194 304 пикселей
     * @param userId пользователь из JWT с ролью тренера
     * @return 204 с Location, 400 для пустого файла или неверного ID, 413 при превышении
     *         лимита, 415 для иного формата, 401/403 без доступа, 404 без команды или 503 при сбое
     * @throws IOException если multipart-файл нельзя прочитать
     * @ignoreParams userId
     */
    @PutMapping(value = "/api/v1/teams/{teamId}/logo",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(COACH)
    public ResponseEntity<Void> replaceLogo(@PathVariable("teamId") @Positive long teamId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal(expression = ID) Number userId) throws IOException {
        return replace(new ImageTarget(userId.longValue(), teamId), file);
    }

    private ResponseEntity<byte[]> read(ImageTarget target) {
        var image = images.read(target);
        if (image.getRedirect() != null) {
            URI location = URI.create(image.getRedirect());
            if (location.isAbsolute() && !("https".equalsIgnoreCase(location.getScheme())
                    || "http".equalsIgnoreCase(location.getScheme()))) {
                throw new NoSuchElementException("IMAGE_NOT_FOUND");
            }
            return ResponseEntity.status(HttpStatus.TEMPORARY_REDIRECT).location(location)
                    .cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .body(image.getBytes());
    }

    private ResponseEntity<Void> replace(ImageTarget target, MultipartFile file)
            throws IOException {
        images.replace(target, file.getBytes());
        return ResponseEntity.noContent().location(URI.create(target.path())).build();
    }
}
