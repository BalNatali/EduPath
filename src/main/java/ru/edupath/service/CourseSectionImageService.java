
package ru.edupath.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.UUID;

// Создаю сервис для загрузки и хранения изображений разделов.
@Service
public class CourseSectionImageService {

    // Определяю папку для сохранения изображений разделов.
    private final Path uploadDirectory = Paths.get(
            "uploads",
            "sections"
    ).toAbsolutePath().normalize();

    // Разрешаю загружать распространённые форматы изображений.
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif"
    );

    // Удаляю физический файл обложки, не затрагивая остальные изображения.
    public void deleteImage(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) return;
        String prefix = "/uploads/sections/";
        if (!imageUrl.startsWith(prefix)) return;
        String filename = imageUrl.substring(prefix.length());
        Path target = uploadDirectory.resolve(filename).normalize();
        if (!target.startsWith(uploadDirectory)) {
            throw new IllegalArgumentException("Недопустимый путь к изображению раздела");
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException exception) {
            throw new IllegalStateException("Не удалось удалить изображение раздела", exception);
        }
    }

    // Сохраняю изображение и возвращаю путь для отображения на сайте.
    public String uploadImage(MultipartFile file) {

        // Проверяю, что пользователь выбрал файл.
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Выбери изображение для загрузки"
            );
        }

        // Ограничиваю размер изображения пятью мегабайтами.
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException(
                    "Размер изображения не должен превышать 5 МБ"
            );
        }

        // Проверяю формат загружаемого изображения.
        String contentType = file.getContentType();

        if (contentType == null
                || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new IllegalArgumentException(
                    "Разрешены изображения JPG, PNG, WEBP и GIF"
            );
        }

        // Проверяю расширение исходного файла.
        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null
                || !originalFilename.matches(
                "(?i)^.+\\.(jpg|jpeg|png|webp|gif)$"
        )) {
            throw new IllegalArgumentException(
                    "Файл должен иметь расширение JPG, JPEG, PNG, WEBP или GIF"
            );
        }

        // Получаю расширение файла.
        String extension = originalFilename
                .substring(originalFilename.lastIndexOf('.') + 1)
                .toLowerCase();

        if ("jpeg".equals(extension)) {
            extension = "jpg";
        }

        // Создаю уникальное имя, чтобы файлы не перезаписывали друг друга.
        String filename = UUID.randomUUID() + "." + extension;

        try {
            // Создаю папку, если её ещё нет.
            Files.createDirectories(uploadDirectory);

            // Проверяю путь, по которому будет сохранён файл.
            Path destination = uploadDirectory.resolve(filename).normalize();

            if (!destination.startsWith(uploadDirectory)) {
                throw new IllegalArgumentException(
                        "Недопустимое имя файла"
                );
            }

            // Сохраняю загруженное изображение.
            file.transferTo(destination);

            // Возвращаю публичный путь к изображению.
            return "/uploads/sections/" + filename;

        } catch (IOException exception) {
            // Сообщаю об ошибке, если файл не удалось сохранить.
            throw new IllegalStateException(
                    "Не удалось сохранить изображение раздела",
                    exception
            );
        }
    }
}
