package ru.edupath.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

// Создаю сервис для раздельного хранения материалов заданий и ответов учеников.
@Service
public class AssignmentFileService {

    // Сохраняю ученические ответы в прежнюю закрытую папку.
    private final Path submissionDirectory = Paths.get(
            "uploads",
            "assignments",
            "files"
    ).toAbsolutePath().normalize();

    // Сохраняю материалы заданий отдельно от ученических ответов.
    private final Path materialDirectory = Paths.get(
            "uploads",
            "assignment-materials"
    ).toAbsolutePath().normalize();

    // Разрешаю загружать документы, архивы и изображения.
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            // Документы и таблицы.
            "pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx", "txt",

            // Архивы и проекты Scratch.
            "zip", "sb3",

            // Roblox Studio и Lua.
            "rbxl", "rbxlx", "rbxm", "rbxmx", "lua",

            // Python.
            "py",

            // JavaScript и веб-разработка.
            "js", "mjs", "ts", "html", "css",

            // Другие языки программирования.
            "java", "c", "cpp", "h", "hpp", "cs",
            "go", "rs", "php", "kt", "swift",

            // Изображения.
            "png", "jpg", "jpeg"
    );

    // Сохраняю ученический ответ в прежнюю папку.
    public String uploadFile(MultipartFile file) {
        return saveFile(file, submissionDirectory,
                "/uploads/assignments/files/");
    }

    // Сохраняю новый материал задания в отдельную папку.
    public String uploadMaterialFile(MultipartFile file) {
        return saveFile(file, materialDirectory,
                "/uploads/assignment-materials/");
    }

    // Проверяю файл и сохраняю его под уникальным именем.
    private String saveFile(
            MultipartFile file,
            Path uploadDirectory,
            String urlPrefix
    ) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Выбери файл для загрузки"
            );
        }

        // Ограничиваю размер одного файла 50 МБ.
        if (file.getSize() > 50L * 1024 * 1024) {
            throw new IllegalArgumentException(
                    "Размер файла не должен превышать 50 МБ"
            );
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null || originalFilename.isBlank()) {
            throw new IllegalArgumentException(
                    "Не удалось определить имя файла"
            );
        }

        // Получаю расширение файла и проверяю его по разрешённому списку.
        int dotIndex = originalFilename.lastIndexOf('.');

        if (dotIndex <= 0 || dotIndex == originalFilename.length() - 1) {
            throw new IllegalArgumentException(
                    "У файла должно быть расширение"
            );
        }

        String extension = originalFilename
                .substring(dotIndex + 1)
                .toLowerCase(Locale.ROOT);

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException(
                    "Разрешены документы, изображения, ZIP, SB3, файлы Python, Lua, Roblox Studio и другие файлы программирования"
            );
        }

        // Генерирую безопасное уникальное имя вместо исходного имени файла.
        String filename = UUID.randomUUID() + "." + extension;

        try {
            // Создаю папку для файлов, если её ещё нет.
            Files.createDirectories(uploadDirectory);

            Path destination = uploadDirectory
                    .resolve(filename)
                    .normalize();

            if (!destination.startsWith(uploadDirectory)) {
                throw new IllegalArgumentException(
                        "Недопустимый путь к файлу"
                );
            }

            // Сохраняю загруженный файл на сервере.
            file.transferTo(destination);

            return urlPrefix + filename;

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Не удалось сохранить файл",
                    exception
            );
        }
    }
}