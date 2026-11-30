
package ru.edupath.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import ru.edupath.dto.CourseRequest;
import ru.edupath.entity.Course;
import ru.edupath.service.CourseService;

import java.util.List;

// Предоставляю API каталога курсов и управление их параметрами.
@RestController
public class CoursesController {

    private final CourseService courseService;

    // Подключаю сервис для работы с курсами.
    public CoursesController(CourseService courseService) {
        this.courseService = courseService;
    }

    // Получаю список всех курсов.
    @GetMapping("/api/courses")
    public List<Course> getCourses() {
        return courseService.getAllCourses();
    }

    // Получаю информацию о выбранном курсе.
    @GetMapping("/api/courses/{id}")
    public Course getCourse(@PathVariable Long id) {
        return courseService.getCourseById(id);
    }

    // Создаю курс со всеми его параметрами.
    @PostMapping("/api/courses")
    public Course createCourse(
            @Valid @RequestBody CourseRequest request
    ) {
        return courseService.createCourse(
                request.getTitle(),
                request.getDescription(),
                request.getSectionId(),
                request.getPrice(),
                request.getImageUrl(),
                request.getKnowledgeLevels(),
                request.getMinAge(),
                request.getMaxAge()
        );
    }

    // Обновляю данные курса, включая рекомендуемый уровень знаний.
    @PutMapping("/api/courses/{id}")
    public Course updateCourse(
            @PathVariable Long id,
            @Valid @RequestBody CourseRequest request
    ) {
        return courseService.updateCourse(
                id,
                request.getTitle(),
                request.getDescription(),
                request.getSectionId(),
                request.getPrice(),
                request.getImageUrl(),
                request.getKnowledgeLevels(),
                request.getMinAge(),
                request.getMaxAge()
        );
    }

    // Удаляю выбранный курс.
    @DeleteMapping("/api/courses/{id}")
    public void deleteCourse(@PathVariable Long id) {
        courseService.deleteCourse(id);
    }
}
