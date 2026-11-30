
package ru.edupath.controller;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ru.edupath.dto.CourseSectionRequest;
import ru.edupath.entity.CourseSection;
import ru.edupath.service.CourseSectionService;

// Создаю REST-контроллер для управления разделами курсов через API
@RestController
@RequestMapping("/api/course-sections")
public class CourseSectionsController {

    private final CourseSectionService courseSectionService;

    // Подключаю сервис для выполнения операций с разделами
    public CourseSectionsController(CourseSectionService courseSectionService) {
        this.courseSectionService = courseSectionService;
    }

    // Получаю список всех разделов курсов
    @GetMapping
    public List<CourseSection> getAllSections() {
        return courseSectionService.getAllSections();
    }

    // Получаю один раздел по его ID
    @GetMapping("/{id}")
    public CourseSection getSectionById(@PathVariable Long id) {
        return courseSectionService.getSectionById(id);
    }

    // Создаю новый раздел после проверки входных данных
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseSection createSection(
            @Valid @RequestBody CourseSectionRequest request) {
        return courseSectionService.createSection(request);
    }

    // Изменяю название и описание существующего раздела
    @PutMapping("/{id}")
    public CourseSection updateSection(
            @PathVariable Long id,
            @Valid @RequestBody CourseSectionRequest request) {
        return courseSectionService.updateSection(id, request);
    }

    // Удаляю раздел, если он существует и в нём нет курсов
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSection(@PathVariable Long id) {
        courseSectionService.deleteSection(id);
    }
}
