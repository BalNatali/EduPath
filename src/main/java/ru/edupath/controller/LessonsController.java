package ru.edupath.controller;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;

import ru.edupath.entity.Lesson;
import ru.edupath.service.LessonService;
import ru.edupath.service.CourseAccessService;

// Создаю контроллер для управления уроками через API.
@RestController
@RequestMapping("/api")
@Validated
public class LessonsController {

    // Подключаю сервис для работы с уроками.
    private final LessonService lessonService;
    private final CourseAccessService courseAccessService;

    // Подключаю необходимые сервисы и репозитории.
    public LessonsController(
            LessonService lessonService,
            CourseAccessService courseAccessService
    ) {
        this.lessonService = lessonService;
        this.courseAccessService = courseAccessService;
    }

    // Получаю все уроки выбранного курса.
    @GetMapping("/courses/{courseId}/lessons")
    public List<Lesson> getLessonsByCourseId(
            @PathVariable
            @Min(value = 1, message = "ID курса должен быть положительным")
            Long courseId,
            Authentication authentication
    ) {
        courseAccessService.requireCourseAccess(courseId, authentication);
        return lessonService.getLessonsByCourseId(courseId);
    }

    // Получаю отдельный урок по ID.
    @GetMapping("/lessons/{id}")
    public Lesson getLessonById(
            @PathVariable
            @Min(value = 1, message = "ID урока должен быть положительным")
            Long id,
            Authentication authentication
    ) {
        Lesson lesson = lessonService.getLessonById(id);
        courseAccessService.requireCourseAccess(lesson.getCourse().getId(), authentication);
        return lesson;
    }

    // Создаю новый урок в выбранном курсе.
    @PostMapping("/courses/{courseId}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    public Lesson createLesson(
            @PathVariable
            @Min(value = 1, message = "ID курса должен быть положительным")
            Long courseId,
            @Valid @RequestBody LessonRequest request
    ) {
        return lessonService.createLesson(
                courseId,
                request.title(),
                request.description(),
                request.orderNumber(),
                request.durationMinutes(),
                request.videoUrl(),
                request.materialsUrl()
        );
    }

    // Обновляю существующий урок.
    @PutMapping("/lessons/{id}")
    public Lesson updateLesson(
            @PathVariable
            @Min(value = 1, message = "ID урока должен быть положительным")
            Long id,
            @Valid @RequestBody LessonRequest request
    ) {
        return lessonService.updateLesson(
                id,
                request.title(),
                request.description(),
                request.orderNumber(),
                request.durationMinutes(),
                request.videoUrl(),
                request.materialsUrl()
        );
    }

    // Удаляю урок по ID.
    @DeleteMapping("/lessons/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLesson(
            @PathVariable
            @Min(value = 1, message = "ID урока должен быть положительным")
            Long id
    ) {
        lessonService.deleteLesson(id);
    }

    // Проверяю данные, которые приходят при создании или изменении урока.
    public record LessonRequest(

            @NotBlank(message = "Название урока не может быть пустым")
            @Size(max = 150, message = "Название урока не должно превышать 150 символов")
            String title,

            @Size(max = 2000, message = "Описание урока не должно превышать 2000 символов")
            String description,

            @Min(value = 1, message = "Порядковый номер урока должен быть не меньше 1")
            Integer orderNumber,

            @Min(value = 5, message = "Продолжительность урока должна быть не меньше 5 минут")
            @Max(value = 180, message = "Продолжительность урока не должна превышать 180 минут")
            Integer durationMinutes,

            @Size(max = 1000, message = "Ссылка на видео не должна превышать 1000 символов")
            String videoUrl,

            @Size(max = 1000, message = "Ссылка на материалы не должна превышать 1000 символов")
            String materialsUrl

    ) {
    }
}