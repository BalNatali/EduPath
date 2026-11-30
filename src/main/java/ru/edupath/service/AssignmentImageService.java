
package ru.edupath.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.UUID;

// Создаю сервис для загрузки и хранения изображений заданий.
@Service
public class AssignmentImageService {

    // Сохраняю изображения в отдельной папке проекта.
    private final Path uploadDirectory = Paths.get(
            "uploads",
            "assignments"
    ).toAbsolutePath().normalize();

    // Разрешаю загружать только распространённые форматы изображений.
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "image/gif"
    );

    // Сохраняю основное изображение задания.
    public String uploadImage(MultipartFile file) {
        return saveImage(file);
    }

    // Сохраняю дополнительное изображение варианта ответа или пары.
    public String uploadAdditionalImage(MultipartFile file) {
        return saveImage(file);
    }

    // Проверяю файл, сохраняю изображение и возвращаю адрес.
    private String saveImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Выбери изображение для загрузки"
            );
        }

        if (file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException(
                    "Размер изображения не должен превышать 5 МБ"
            );
        }

        String contentType = file.getContentType();

        if (contentType == null
                || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new IllegalArgumentException(
                    "Разрешены изображения JPG, PNG, WEBP и GIF"
            );
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null
                || !originalFilename.matches(
                "(?i)^.*\\.(jpg|jpeg|png|webp|gif)$")) {
            throw new IllegalArgumentException(
                    "Файл должен иметь расширение JPG, JPEG, PNG, WEBP или GIF"
            );
        }

        String extension = originalFilename
                .substring(originalFilename.lastIndexOf('.') + 1)
                .toLowerCase();

        if ("jpeg".equals(extension)) {
            extension = "jpg";
        }

        String filename = UUID.randomUUID() + "." + extension;

        try {
            Files.createDirectories(uploadDirectory);

            Path destination = uploadDirectory
                    .resolve(filename)
                    .normalize();

            if (!destination.startsWith(uploadDirectory)) {
                throw new IllegalArgumentException(
                        "Недопустимое имя файла"
                );
            }

            file.transferTo(destination);

            return "/uploads/assignments/" + filename;
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Не удалось сохранить изображение",
                    exception
            );
        }
    }
}
