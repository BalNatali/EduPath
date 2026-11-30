package ru.edupath.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.dto.CourseSectionRequest;
import ru.edupath.entity.CourseSection;
import ru.edupath.exception.CourseSectionAlreadyExistsException;
import ru.edupath.exception.CourseSectionNotEmptyException;
import ru.edupath.exception.CourseSectionNotFoundException;
import ru.edupath.repository.CourseRepository;
import ru.edupath.repository.CourseSectionRepository;
import ru.edupath.repository.DiagnosticResultRepository;
import ru.edupath.repository.DiagnosticTestRepository;

// Создаю сервис для управления разделами курсов.
@Service
public class CourseSectionService {

    private final CourseSectionRepository courseSectionRepository;
    private final CourseRepository courseRepository;
    private final DiagnosticResultRepository diagnosticResultRepository;
    private final DiagnosticTestRepository diagnosticTestRepository;

    // Подключаю репозитории для работы с разделами, курсами и диагностикой.
    public CourseSectionService(
            CourseSectionRepository courseSectionRepository,
            CourseRepository courseRepository,
            DiagnosticResultRepository diagnosticResultRepository,
            DiagnosticTestRepository diagnosticTestRepository
    ) {
        this.courseSectionRepository = courseSectionRepository;
        this.courseRepository = courseRepository;
        this.diagnosticResultRepository = diagnosticResultRepository;
        this.diagnosticTestRepository = diagnosticTestRepository;
    }

    // Получаю список всех разделов курсов.
    @Transactional(readOnly = true)
    public List<CourseSection> getAllSections() {
        return courseSectionRepository.findAll();
    }

    // Получаю раздел по ID или сообщаю, что он не найден.
    @Transactional(readOnly = true)
    public CourseSection getSectionById(Long id) {
        return courseSectionRepository.findById(id)
                .orElseThrow(() -> new CourseSectionNotFoundException(id));
    }

    // Создаю новый раздел после проверки названия.
    @Transactional
    public CourseSection createSection(CourseSectionRequest request) {
        String name = request.getName().trim();

        // Проверяю, не существует ли раздел с таким названием.
        if (courseSectionRepository.existsByName(name)) {
            throw new CourseSectionAlreadyExistsException(name);
        }

        // Заполняю новый раздел данными из запроса.
        CourseSection section = new CourseSection();
        section.setName(name);
        section.setDescription(normalizeDescription(request.getDescription()));
        section.setImageUrl(normalizeImageUrl(request.getImageUrl()));

        // Сохраняю новый раздел в базе данных.
        return courseSectionRepository.save(section);
    }

    // Обновляю название, описание и изображение существующего раздела.
    @Transactional
    public CourseSection updateSection(Long id, CourseSectionRequest request) {
        // Получаю раздел, который нужно изменить.
        CourseSection section = getSectionById(id);
        String name = request.getName().trim();

        // Проверяю, не занято ли новое название другим разделом.
        if (courseSectionRepository.existsByNameAndIdNot(name, id)) {
            throw new CourseSectionAlreadyExistsException(name);
        }

        // Обновляю основные данные раздела.
        section.setName(name);
        section.setDescription(normalizeDescription(request.getDescription()));
        section.setImageUrl(normalizeImageUrl(request.getImageUrl()));

        // Сохраняю изменения в базе данных.
        return courseSectionRepository.save(section);
    }

    // Сохраняю путь к загруженной обложке существующего раздела.
    @Transactional
    public CourseSection updateSectionImage(Long id, String imageUrl) {
        // Получаю раздел, к которому нужно привязать изображение.
        CourseSection section = getSectionById(id);

        // Обновляю только обложку, сохраняя название и описание.
        section.setImageUrl(normalizeImageUrl(imageUrl));

        // Сохраняю обновлённую обложку.
        return courseSectionRepository.save(section);
    }

    // Удаляю раздел, предварительно проверяя связанные учебные данные.
    @Transactional
    public void deleteSection(Long id) {
        // Проверяю, что раздел существует.
        CourseSection section = getSectionById(id);

        // Не разрешаю удалять раздел, в котором остались курсы.
        if (courseRepository.existsBySection_Id(id)) {
            throw new CourseSectionNotEmptyException();
        }

        // Сохраняю диагностические тесты, пока они привязаны к разделу.
        if (diagnosticTestRepository.existsBySection_Id(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Нельзя удалить раздел: сначала перенесите или удалите диагностические тесты."
            );
        }

        // Сохраняю результаты учеников, отвязывая их от раздела.
        diagnosticResultRepository.detachSectionFromResults(id);

        // Удаляю раздел после обработки связанных результатов.
        courseSectionRepository.delete(section);
    }

    // Привожу пустое описание к null.
    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }

    // Привожу пустую ссылку на изображение к null.
    private String normalizeImageUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return null;
        }
        return imageUrl.trim();
    }
}
