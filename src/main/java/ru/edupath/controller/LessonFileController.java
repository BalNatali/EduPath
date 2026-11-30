package ru.edupath.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.Lesson;
import ru.edupath.entity.LessonMaterial;
import ru.edupath.entity.User;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.LessonMaterialRepository;
import ru.edupath.repository.LessonRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.AdminPermissionService;
import ru.edupath.security.JwtService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.util.Collections;

// Организую загрузку, получение и защищённое скачивание файлов уроков.
@RestController
@RequestMapping("/api/lessons")
public class LessonFileController {

    private static final long MAX_IMAGE_SIZE = 10L * 1024 * 1024;
    private static final long MAX_MATERIAL_SIZE = 50L * 1024 * 1024;
    private static final long MAX_VIDEO_SIZE = 500L * 1024 * 1024;

    private static final ZoneId MOSCOW_ZONE =
            ZoneId.of("Europe/Moscow");

    private static final Set<String> IMAGE_EXTENSIONS =
            Set.of(".png", ".jpg", ".jpeg", ".webp");

    private static final Set<String> VIDEO_EXTENSIONS =
            Set.of(".mp4", ".webm", ".mov", ".m4v");

    private static final Set<String> MATERIAL_EXTENSIONS =
            Set.of(".pdf", ".doc", ".docx", ".ppt", ".pptx",
                    ".xls", ".xlsx", ".txt", ".zip");

    private final LessonRepository lessonRepository;
    private final LessonMaterialRepository materialRepository;
    private final UserRepository userRepository;
    private final UserCourseAccessRepository accessRepository;
    private final AdminPermissionService permissionService;
    private final JwtService jwtService;

    // Подключаю репозитории уроков, материалов и прав доступа.
    public LessonFileController(
            LessonRepository lessonRepository,
            LessonMaterialRepository materialRepository,
            UserRepository userRepository,
            UserCourseAccessRepository accessRepository,
            AdminPermissionService permissionService,
            JwtService jwtService
    ) {
        this.lessonRepository = lessonRepository;
        this.materialRepository = materialRepository;
        this.userRepository = userRepository;
        this.accessRepository = accessRepository;
        this.permissionService = permissionService;
        this.jwtService = jwtService;
    }

    // Выдаю ссылку на видео только после проверки действующего доступа к уроку.
    @GetMapping("/{lessonId}/video/access")
    public ResponseEntity<?> getVideoAccess(
            @PathVariable Long lessonId,
            Authentication authentication
    ) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Урок не найден"
                ));
        checkLessonAccess(lesson, authentication);
        Path videoPath = resolvePath(
                lesson.getVideoUrl(), "uploads/lessons/videos"
        );
        if (videoPath == null || !Files.isRegularFile(videoPath)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Видео не найдено");
        }
        String token = jwtService.generateLessonVideoToken(
                authentication.getName(), lessonId
        );
        return ResponseEntity.ok(Map.of(
                "streamUrl", "/api/lessons/" + lessonId
                        + "/video/stream?token=" + token
        ));
    }

    // Передаю видео потоком после повторной проверки временного токена и прав пользователя.
    @GetMapping("/{lessonId}/video/stream")
    public ResponseEntity<Resource> streamVideo(
            @PathVariable Long lessonId,
            @RequestParam("token") String token
    ) {
        if (!jwtService.isLessonVideoTokenValid(token, lessonId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Ссылка на видео истекла");
        }
        String email = jwtService.extractEmail(token);
        Authentication mediaAuthentication = new UsernamePasswordAuthenticationToken(
                email, null, Collections.emptyList()
        );
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Урок не найден"
                ));
        checkLessonAccess(lesson, mediaAuthentication);
        Path videoPath = resolvePath(
                lesson.getVideoUrl(), "uploads/lessons/videos"
        );
        if (videoPath == null || !Files.isRegularFile(videoPath)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Видео не найдено");
        }
        try {
            Resource resource = new FileSystemResource(videoPath);
            String contentType = Files.probeContentType(videoPath);
            return ResponseEntity.ok()
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .cacheControl(org.springframework.http.CacheControl.noStore())
                    .contentType(contentType == null
                            ? MediaType.APPLICATION_OCTET_STREAM
                            : MediaType.parseMediaType(contentType))
                    .contentLength(Files.size(videoPath))
                    .body(resource);
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Не удалось прочитать видео"
            );
        }
    }

    // Получаю все дополнительные материалы урока с защищёнными ссылками.
    @GetMapping("/{lessonId}/materials")
    public ResponseEntity<?> getMaterials(
            @PathVariable Long lessonId,
            Authentication authentication
    ) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElse(null);

        if (lesson == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Урок не найден"));
        }

        checkLessonAccess(lesson, authentication);

        List<Map<String, Object>> materials = new ArrayList<>();

        for (LessonMaterial material :
                materialRepository.findAllByLesson_IdOrderByCreatedAtAsc(
                        lessonId
                )) {

            Map<String, Object> item = new LinkedHashMap<>();

            item.put("id", material.getId());
            item.put("fileName", material.getFileName());
            item.put(
                    "downloadUrl",
                    "/api/lessons/" + lessonId
                            + "/materials/" + material.getId()
                            + "/download"
            );
            item.put("createdAt", material.getCreatedAt());

            if (hasManagementAccess(authentication)) {
                item.put("fileUrl", material.getFileUrl());
            }

            materials.add(item);
        }

        // Сохраняю возможность скачать старый материал, добавленный до появления списка файлов.
        String legacyUrl = lesson.getMaterialsUrl();

        if (legacyUrl != null
                && !legacyUrl.isBlank()
                && !materialRepository.existsByLesson_IdAndFileUrl(
                        lessonId, legacyUrl
                )) {

            Path legacyPath = resolveMaterialPath(legacyUrl);

            if (legacyPath != null) {
                String legacyFileName =
                        legacyPath.getFileName().toString();

                Map<String, Object> item = new LinkedHashMap<>();

                item.put("id", null);
                item.put("fileName", legacyFileName);
                item.put(
                        "downloadUrl",
                        "/api/lessons/" + lessonId
                                + "/materials/legacy-download"
                );
                item.put("legacy", true);

                if (hasManagementAccess(authentication)) {
                    item.put("fileUrl", legacyUrl);
                }

                materials.add(item);
            }
        }

        return ResponseEntity.ok(materials);
    }

    // Скачиваю отдельный материал после проверки доступа к курсу.
    @GetMapping("/{lessonId}/materials/{materialId}/download")
    public ResponseEntity<Resource> downloadMaterial(
            @PathVariable Long lessonId,
            @PathVariable Long materialId,
            Authentication authentication
    ) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Урок не найден"
                ));

        checkLessonAccess(lesson, authentication);

        LessonMaterial material = materialRepository
                .findById(materialId)
                .filter(item -> item.getLesson().getId().equals(lessonId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Материал не найден"
                ));

        Path filePath = resolveMaterialPath(material.getFileUrl());

        if (filePath == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Файл не найден"
            );
        }

        return attachmentResponse(filePath, material.getFileName());
    }

    // Скачиваю прежний материал урока, сохраняя совместимость со старыми записями.
    @GetMapping("/{lessonId}/materials/legacy-download")
    public ResponseEntity<Resource> downloadLegacyMaterial(
            @PathVariable Long lessonId,
            Authentication authentication
    ) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Урок не найден"
                ));

        checkLessonAccess(lesson, authentication);

        String legacyUrl = lesson.getMaterialsUrl();

        if (legacyUrl == null || legacyUrl.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Материал не найден"
            );
        }

        Path filePath = resolveMaterialPath(legacyUrl);

        if (filePath == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Файл не найден"
            );
        }

        return attachmentResponse(
                filePath,
                filePath.getFileName().toString()
        );
    }

    // Загружаю видеоурок.
    @PostMapping(
            value = "/{lessonId}/video",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> uploadVideo(
            @PathVariable Long lessonId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication
    ) {
        return uploadSingleFile(
                lessonId, file, authentication,
                "uploads/lessons/videos",
                VIDEO_EXTENSIONS, MAX_VIDEO_SIZE, "video"
        );
    }

    // Загружаю изображение для оформления урока.
    @PostMapping(
            value = "/{lessonId}/image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> uploadImage(
            @PathVariable Long lessonId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication
    ) {
        return uploadSingleFile(
                lessonId, file, authentication,
                "uploads/lessons/images",
                IMAGE_EXTENSIONS, MAX_IMAGE_SIZE, "image"
        );
    }

    // Добавляю отдельный материал, не заменяя ранее загруженные файлы.
    @PostMapping(
            value = "/{lessonId}/materials",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> uploadMaterials(
            @PathVariable Long lessonId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication
    ) {
        if (!hasLessonManagementPermission(authentication)) {
            return forbiddenResponse();
        }

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElse(null);

        if (lesson == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Урок не найден"));
        }

        ResponseEntity<?> validation = validateFile(
                file, MATERIAL_EXTENSIONS, MAX_MATERIAL_SIZE
        );

        if (validation != null) {
            return validation;
        }

        Path destination = null;

        try {
            String extension = getExtension(file.getOriginalFilename());

            Path uploadDirectory = Paths.get(
                    "uploads", "lessons", "materials"
            ).toAbsolutePath().normalize();

            Files.createDirectories(uploadDirectory);

            String storedName = UUID.randomUUID() + extension;

            destination = uploadDirectory.resolve(storedName).normalize();

            if (!destination.startsWith(uploadDirectory)) {
                return ResponseEntity.badRequest()
                        .body(Map.of("message", "Некорректное имя файла"));
            }

            file.transferTo(destination);

            String originalName = Paths.get(
                    file.getOriginalFilename()
            ).getFileName().toString();

            LessonMaterial material = new LessonMaterial();
            material.setLesson(lesson);
            material.setFileName(originalName);
            material.setFileUrl(
                    "/uploads/lessons/materials/" + storedName
            );

            material = materialRepository.save(material);

            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "id", material.getId(),
                    "fileName", material.getFileName(),
                    "downloadUrl",
                    "/api/lessons/" + lessonId
                            + "/materials/" + material.getId()
                            + "/download",
                    "message", "Материал успешно загружен"
            ));

        } catch (IOException exception) {
            deletePhysicalFile(destination);

            return ResponseEntity.internalServerError()
                    .body(Map.of("message", "Не удалось сохранить файл"));
        }
    }

    // Удаляю конкретный дополнительный материал урока.
    @DeleteMapping("/{lessonId}/materials/{materialId}")
    public ResponseEntity<?> deleteMaterial(
            @PathVariable Long lessonId,
            @PathVariable Long materialId,
            Authentication authentication
    ) {
        if (!hasLessonManagementPermission(authentication)) {
            return forbiddenResponse();
        }

        LessonMaterial material = materialRepository
                .findById(materialId)
                .filter(item -> item.getLesson().getId().equals(lessonId))
                .orElse(null);

        if (material == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Материал не найден"));
        }

        Path filePath = resolveMaterialPath(material.getFileUrl());

        if (filePath == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Некорректный путь к файлу"));
        }

        try {
            Files.deleteIfExists(filePath);
            materialRepository.delete(material);

            return ResponseEntity.ok(
                    Map.of("message", "Материал удалён")
            );
        } catch (IOException exception) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("message", "Не удалось удалить файл"));
        }
    }

    // Удаляю прежние одиночные файлы урока.
    @DeleteMapping("/{lessonId}/{fileType}")
    public ResponseEntity<?> deleteFile(
            @PathVariable Long lessonId,
            @PathVariable String fileType,
            Authentication authentication
    ) {
        if (!hasLessonManagementPermission(authentication)) {
            return forbiddenResponse();
        }

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElse(null);

        if (lesson == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Урок не найден"));
        }

        String currentUrl;
        String folder;

        switch (fileType) {
            case "image" -> {
                currentUrl = lesson.getImageUrl();
                folder = "uploads/lessons/images";
            }
            case "video" -> {
                currentUrl = lesson.getVideoUrl();
                folder = "uploads/lessons/videos";
            }
            case "materials" -> {
                currentUrl = lesson.getMaterialsUrl();
                folder = "uploads/lessons/materials";
            }
            default -> {
                return ResponseEntity.badRequest()
                        .body(Map.of("message", "Неизвестный тип файла"));
            }
        }

        if (currentUrl == null || currentUrl.isBlank()) {
            return ResponseEntity.ok(
                    Map.of("message", "Файл уже отсутствует")
            );
        }

        Path filePath = resolvePath(currentUrl, folder);

        if (filePath == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Некорректный путь к файлу"));
        }

        try {
            Files.deleteIfExists(filePath);

            switch (fileType) {
                case "image" -> lesson.setImageUrl(null);
                case "video" -> lesson.setVideoUrl(null);
                case "materials" -> lesson.setMaterialsUrl(null);
                default -> {
                    return ResponseEntity.badRequest()
                            .body(Map.of("message", "Неизвестный тип файла"));
                }
            }

            lessonRepository.save(lesson);

            return ResponseEntity.ok(Map.of("message", "Файл удалён"));
        } catch (IOException exception) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("message", "Не удалось удалить файл"));
        }
    }

    // Сохраняю одиночные изображение и видео.
    private ResponseEntity<?> uploadSingleFile(
            Long lessonId,
            MultipartFile file,
            Authentication authentication,
            String folder,
            Set<String> allowedExtensions,
            long maxSize,
            String fileType
    ) {
        if (!hasLessonManagementPermission(authentication)) {
            return forbiddenResponse();
        }

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElse(null);

        if (lesson == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", "Урок не найден"));
        }

        ResponseEntity<?> validation =
                validateFile(file, allowedExtensions, maxSize);

        if (validation != null) {
            return validation;
        }

        Path destination = null;

        try {
            String extension = getExtension(file.getOriginalFilename());

            Path uploadDirectory = Paths.get(folder)
                    .toAbsolutePath()
                    .normalize();

            Files.createDirectories(uploadDirectory);

            String storedName = UUID.randomUUID() + extension;

            destination = uploadDirectory.resolve(storedName).normalize();

            if (!destination.startsWith(uploadDirectory)) {
                return ResponseEntity.badRequest()
                        .body(Map.of("message", "Некорректное имя файла"));
            }

            file.transferTo(destination);

            String fileUrl = "/" + folder + "/" + storedName;

            if ("video".equals(fileType)) {
                lesson.setVideoUrl(fileUrl);
            } else {
                lesson.setImageUrl(fileUrl);
            }

            lessonRepository.save(lesson);

            return ResponseEntity.ok(Map.of(
                    "message", "Файл успешно загружен",
                    "url", fileUrl
            ));

        } catch (IOException exception) {
            deletePhysicalFile(destination);

            return ResponseEntity.internalServerError()
                    .body(Map.of("message", "Не удалось сохранить файл"));
        }
    }

    // Проверяю доступ ученика к курсу перед выдачей учебного материала.
    private void checkLessonAccess(
            Lesson lesson,
            Authentication authentication
    ) {
        if (authentication == null
                || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо войти в аккаунт"
            );
        }

        User user = userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));

        // Разрешаю администратору и сотрудникам с правом управления уроками.
        if (user.getRole() == UserRole.ADMIN
                || permissionService.effectivePermissions(user)
                .contains(AdminPermission.MANAGE_LESSONS)) {
            return;
        }

        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Материалы доступны только ученику с назначенным доступом"
            );
        }

        Long courseId = lesson.getCourse().getId();

        boolean allowed = accessRepository
                .findByUser_IdAndCourse_Id(user.getId(), courseId)
                .filter(UserCourseAccess::isEnabled)
                .filter(access -> access.getAccessUntil() != null)
                .filter(access -> !access.getAccessUntil().isBefore(
                        LocalDate.now(MOSCOW_ZONE)
                ))
                .isPresent();

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "У тебя нет действующего доступа к этому курсу"
            );
        }
    }

    // Проверяю, может ли сотрудник видеть внутренние пути к файлам.
    private boolean hasManagementAccess(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }

        User user = userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElse(null);

        return user != null && permissionService.effectivePermissions(user)
                .contains(AdminPermission.MANAGE_LESSONS);
    }

    // Проверяю отдельное разрешение на управление файлами уроков.
    private boolean hasLessonManagementPermission(Authentication authentication) {
        return hasManagementAccess(authentication);
    }

    // Возвращаю ответ об отсутствии необходимых прав.
    private ResponseEntity<?> forbiddenResponse() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", "Недостаточно прав для управления материалами урока"));
    }

    // Возвращаю файл как вложение, а не как публичный статический ресурс.
    private ResponseEntity<Resource> attachmentResponse(
            Path filePath,
            String fileName
    ) {
        try {
            if (!Files.isRegularFile(filePath)) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Файл не найден"
                );
            }

            Resource resource = new FileSystemResource(filePath);

            ContentDisposition disposition =
                    ContentDisposition.attachment()
                            .filename(fileName, StandardCharsets.UTF_8)
                            .build();

            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            disposition.toString()
                    )
                    .contentLength(Files.size(filePath))
                    .body(resource);

        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Не удалось прочитать файл"
            );
        }
    }

    // Проверяю размер и расширение загружаемого файла.
    private ResponseEntity<?> validateFile(
            MultipartFile file,
            Set<String> allowedExtensions,
            long maxSize
    ) {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Выберите файл для загрузки"));
        }

        if (file.getSize() > maxSize) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Размер файла превышает допустимый лимит"));
        }

        String extension = getExtension(file.getOriginalFilename());

        if (!allowedExtensions.contains(extension)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Формат загружаемого файла не поддерживается"));
        }

        return null;
    }

    // Получаю расширение файла.
    private String getExtension(String originalName) {
        if (originalName == null) {
            return "";
        }

        int dotIndex = originalName.lastIndexOf('.');

        return dotIndex >= 0
                ? originalName.substring(dotIndex).toLowerCase()
                : "";
    }

    // Проверяю путь к материалу перед скачиванием или удалением.
    private Path resolveMaterialPath(String fileUrl) {
        return resolvePath(fileUrl, "uploads/lessons/materials");
    }

    // Разрешаю работу только с файлами внутри указанной папки.
    private Path resolvePath(String fileUrl, String folder) {
        String expectedPrefix = "/" + folder + "/";

        if (fileUrl == null || !fileUrl.startsWith(expectedPrefix)) {
            return null;
        }

        Path uploadDirectory = Paths.get(folder)
                .toAbsolutePath()
                .normalize();

        Path filePath = Paths.get(fileUrl.substring(1))
                .toAbsolutePath()
                .normalize();

        return filePath.startsWith(uploadDirectory)
                ? filePath
                : null;
    }

    // Удаляю файл, если сохранение записи не удалось.
    private void deletePhysicalFile(Path filePath) {
        if (filePath == null) {
            return;
        }

        try {
            Files.deleteIfExists(filePath);
        } catch (IOException ignored) {
            // Не прерываю обработку исходной ошибки.
        }
    }
}
