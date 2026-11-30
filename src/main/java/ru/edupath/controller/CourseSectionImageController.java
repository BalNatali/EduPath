
package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.entity.CourseSection;
import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.User;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.CourseSectionImageService;
import ru.edupath.service.AdminPermissionService;
import ru.edupath.service.CourseSectionService;

// Создаю API для загрузки обложек разделов.
@RestController
@RequestMapping("/api/course-sections")
public class CourseSectionImageController {

    private final CourseSectionImageService imageService;
    private final CourseSectionService courseSectionService;
    private final UserRepository userRepository;
    private final AdminPermissionService permissionService;

    // Получаю сервисы для загрузки изображений, разделов и проверки пользователя.
    public CourseSectionImageController(
            CourseSectionImageService imageService,
            CourseSectionService courseSectionService,
            UserRepository userRepository,
            AdminPermissionService permissionService
    ) {
        this.imageService = imageService;
        this.courseSectionService = courseSectionService;
        this.userRepository = userRepository;
        this.permissionService = permissionService;
    }

    // Разрешаю администратору загрузить обложку выбранного раздела.
    @PostMapping(
            value = "/{sectionId}/image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public CourseSectionImageResponse uploadImage(
            @PathVariable Long sectionId,
            @RequestParam("file") MultipartFile file
    ) {
        // Проверяю права администратора.
        checkAdminAccess();

        // Проверяю, что раздел существует.
        courseSectionService.getSectionById(sectionId);

        // Сохраняю изображение и получаю путь к нему.
        String imageUrl = imageService.uploadImage(file);

        // Сохраняю путь к изображению в разделе.
        CourseSection section = courseSectionService.updateSectionImage(
                sectionId,
                imageUrl
        );

        // Возвращаю идентификатор раздела и путь к обложке.
        return new CourseSectionImageResponse(
                section.getId(),
                section.getImageUrl()
        );
    }

    // Удаляю только обложку раздела, сохраняя сам раздел и его курсы.
    @DeleteMapping("/{sectionId}/image")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteImage(@PathVariable Long sectionId) {
        checkAdminAccess();
        CourseSection section = courseSectionService.getSectionById(sectionId);
        imageService.deleteImage(section.getImageUrl());
        courseSectionService.updateSectionImage(sectionId, null);
    }

    // Проверяю роль пользователя перед загрузкой файла.
    private void checkAdminAccess() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Войди в аккаунт администратора"
            );
        }

        User user = userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Пользователь не найден"
                ));

        if (!permissionService.effectivePermissions(user).contains(AdminPermission.MANAGE_COURSES)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Загружать обложки может только администратор"
            );
        }
    }

    // Возвращаю идентификатор раздела и путь к его обложке.
    public record CourseSectionImageResponse(
            Long sectionId,
            String imageUrl
    ) {
    }
}
