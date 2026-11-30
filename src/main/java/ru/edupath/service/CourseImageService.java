
package ru.edupath.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.UUID;

// Создаю сервис для загрузки и хранения обложек курсов.
@Service
public class CourseImageService {

    // Определяю папку для хранения обложек курсов.
    private final Path uploadDirectory = Paths.get(
            "uploads",
            "courses"
    ).toAbsolutePath().normalize();

    // Разрешаю загружать распространённые форматы изображений.
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif"
    );

    // Сохраняю изображение и возвращаю путь для отображения на сайте.
    public String uploadImage(MultipartFile file) {

        // Проверяю, что пользователь выбрал изображение.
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

        // Проверяю MIME-тип изображения.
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

        // Генерирую уникальное имя файла.
        String filename = UUID.randomUUID() + "." + extension;

        try {
            // Создаю папку для обложек, если её ещё нет.
            Files.createDirectories(uploadDirectory);

            // Определяю безопасный путь сохранения файла.
            Path destination = uploadDirectory.resolve(filename).normalize();

            if (!destination.startsWith(uploadDirectory)) {
                throw new IllegalArgumentException(
                        "Недопустимое имя файла"
                );
            }

            // Сохраняю загруженное изображение.
            file.transferTo(destination);

            // Возвращаю публичный путь к обложке курса.
            return "/uploads/courses/" + filename;

        } catch (IOException exception) {
            // Сообщаю об ошибке при сохранении изображения.
            throw new IllegalStateException(
                    "Не удалось сохранить обложку курса",
                    exception
            );
        }
    }

    // Удаляю только обложку, сохранённую в папке курсов.
    public void deleteImage(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return;
        }

        String prefix = "/uploads/courses/";
        if (!imageUrl.startsWith(prefix)) {
            return;
        }

        String filename = imageUrl.substring(prefix.length());

        if (filename.isBlank()
                || filename.contains("/")
                || filename.contains("\\")
                || ".".equals(filename)
                || "..".equals(filename)) {
            throw new IllegalArgumentException("Некорректный путь к обложке");
        }

        Path filePath = uploadDirectory.resolve(filename).normalize();

        if (!filePath.startsWith(uploadDirectory)) {
            throw new IllegalArgumentException("Недопустимый путь к файлу");
        }

        try {
            Files.deleteIfExists(filePath);
        } catch (IOException exception) {
            throw new IllegalStateException("Не удалось удалить обложку курса", exception);
        }
    }

}
