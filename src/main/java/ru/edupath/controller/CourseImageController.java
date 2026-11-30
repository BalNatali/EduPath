
package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.entity.Course;
import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.User;
import ru.edupath.repository.UserRepository;
import ru.edupath.service.CourseImageService;
import ru.edupath.service.AdminPermissionService;
import ru.edupath.service.CourseService;

// Создаю API для загрузки обложек курсов.
@RestController
@RequestMapping("/api/courses")
public class CourseImageController {

    private final CourseImageService imageService;
    private final CourseService courseService;
    private final UserRepository userRepository;
    private final AdminPermissionService permissionService;

    // Подключаю сервисы для работы с курсами, изображениями и пользователями.
    public CourseImageController(
            CourseImageService imageService,
            CourseService courseService,
            UserRepository userRepository,
            AdminPermissionService permissionService
    ) {
        this.imageService = imageService;
        this.courseService = courseService;
        this.userRepository = userRepository;
        this.permissionService = permissionService;
    }

    // Разрешаю администратору загрузить обложку выбранного курса.
    @PostMapping(
            value = "/{courseId}/image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public CourseImageResponse uploadImage(
            @PathVariable Long courseId,
            @RequestParam("file") MultipartFile file
    ) {
        // Проверяю права администратора.
        checkAdminAccess();

        // Проверяю, что курс существует.
        courseService.getCourseById(courseId);

        // Сохраняю изображение и получаю путь к нему.
        String imageUrl = imageService.uploadImage(file);

        // Сохраняю путь к обложке в курсе.
        Course course = courseService.updateCourseImage(courseId, imageUrl);

        // Возвращаю идентификатор курса и путь к обложке.
        return new CourseImageResponse(
                course.getId(),
                course.getImageUrl()
        );
    }


    // Удаляю обложку курса и очищаю ссылку в базе данных.
    @DeleteMapping("/{courseId}/image")
    public CourseImageResponse deleteImage(@PathVariable Long courseId) {
        checkAdminAccess();

        Course course = courseService.getCourseById(courseId);
        String currentImageUrl = course.getImageUrl();

        Course updatedCourse = courseService.updateCourseImage(courseId, null);
        imageService.deleteImage(currentImageUrl);

        return new CourseImageResponse(
                updatedCourse.getId(),
                updatedCourse.getImageUrl()
        );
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

    // Возвращаю идентификатор курса и путь к его обложке.
    public record CourseImageResponse(
            Long courseId,
            String imageUrl
    ) {
    }
}
