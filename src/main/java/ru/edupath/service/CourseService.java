package ru.edupath.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.edupath.entity.Course;
import ru.edupath.entity.CourseSection;
import ru.edupath.exception.CourseAlreadyExistsException;
import ru.edupath.exception.CourseNotFoundException;
import ru.edupath.exception.CourseSectionNotFoundException;
import ru.edupath.repository.CourseRepository;
import ru.edupath.repository.CourseSectionRepository;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// Управляю курсами, их стоимостью, разделами, обложками, возрастом и уровнями знаний.
@Service
public class CourseService {
    private static final List<String> LEVEL_ORDER =
            List.of("BEGINNER", "INTERMEDIATE", "ADVANCED");

    private final CourseRepository courseRepository;
    private final CourseSectionRepository courseSectionRepository;
    private final LearningDataCleanupService cleanupService;

    public CourseService(CourseRepository courseRepository,
                         CourseSectionRepository courseSectionRepository,
                         LearningDataCleanupService cleanupService) {
        this.courseRepository = courseRepository;
        this.courseSectionRepository = courseSectionRepository;
        this.cleanupService = cleanupService;
    }

    @Transactional(readOnly = true)
    public List<Course> getAllCourses() {
        return courseRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Course getCourseById(Long id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));
    }

    public Course createCourse(String title, String description) {
        return createCourse(title, description, null, null, null, (String) null);
    }

    @Transactional
    public Course createCourse(String title, String description, Long sectionId) {
        return createCourse(title, description, sectionId, null, null, (String) null);
    }

    // Сохраняю прежний метод создания с одним уровнем.
    @Transactional
    public Course createCourse(String title, String description, Long sectionId,
                               BigDecimal price, String imageUrl, String knowledgeLevel) {
        return createCourse(title, description, sectionId, price, imageUrl,
                legacyLevels(knowledgeLevel), null, null);
    }

    @Transactional
    public Course createCourse(String title, String description, Long sectionId,
                               BigDecimal price, String imageUrl, String knowledgeLevel,
                               Integer minAge, Integer maxAge) {
        return createCourse(title, description, sectionId, price, imageUrl,
                legacyLevels(knowledgeLevel), minAge, maxAge);
    }

    // Создаю курс с несколькими уровнями знаний.
    @Transactional
    public Course createCourse(String title, String description, Long sectionId,
                               BigDecimal price, String imageUrl, Set<String> levels,
                               Integer minAge, Integer maxAge) {
        validateAgeRange(minAge, maxAge);
        if (courseRepository.existsByTitle(title)) {
            throw new CourseAlreadyExistsException(title);
        }

        Course course = new Course();
        course.setTitle(title);
        course.setDescription(description);
        course.setPrice(price);
        course.setImageUrl(normalizeImageUrl(imageUrl));
        course.setSection(getSection(sectionId));
        applyKnowledgeLevels(course, normalizeKnowledgeLevels(levels));
        course.setMinAge(minAge);
        course.setMaxAge(maxAge);
        return courseRepository.save(course);
    }

    @Transactional
    public Course createCourse(String title, String description, Long sectionId,
                               BigDecimal price, String imageUrl) {
        return createCourse(title, description, sectionId, price, imageUrl, (String) null);
    }

    public Course updateCourse(Long id, String title, String description) {
        return updateCourse(id, title, description, null);
    }

    @Transactional
    public Course updateCourse(Long id, String title, String description, Long sectionId) {
        Course course = getCourseById(id);
        checkTitle(title, id);
        course.setTitle(title);
        course.setDescription(description);
        if (sectionId != null) course.setSection(getSection(sectionId));
        return courseRepository.save(course);
    }

    @Transactional
    public Course updateCourse(Long id, String title, String description, Long sectionId,
                               BigDecimal price, String imageUrl) {
        return updateCourse(id, title, description, sectionId, price, imageUrl, (String) null);
    }

    // Сохраняю прежний метод обновления с одним уровнем.
    @Transactional
    public Course updateCourse(Long id, String title, String description, Long sectionId,
                               BigDecimal price, String imageUrl, String knowledgeLevel) {
        return updateCourse(id, title, description, sectionId, price, imageUrl,
                knowledgeLevel, null, null);
    }

    @Transactional
    public Course updateCourse(Long id, String title, String description, Long sectionId,
                               BigDecimal price, String imageUrl, String knowledgeLevel,
                               Integer minAge, Integer maxAge) {
        return updateCourse(id, title, description, sectionId, price, imageUrl,
                legacyLevels(knowledgeLevel), minAge, maxAge);
    }

    // Обновляю курс с несколькими уровнями знаний.
    @Transactional
    public Course updateCourse(Long id, String title, String description, Long sectionId,
                               BigDecimal price, String imageUrl, Set<String> levels,
                               Integer minAge, Integer maxAge) {
        validateAgeRange(minAge, maxAge);
        Course course = getCourseById(id);
        checkTitle(title, id);
        course.setTitle(title);
        course.setDescription(description);
        course.setPrice(price);
        if (imageUrl != null) course.setImageUrl(normalizeImageUrl(imageUrl));
        if (sectionId != null) course.setSection(getSection(sectionId));
        applyKnowledgeLevels(course, normalizeKnowledgeLevels(levels));
        course.setMinAge(minAge);
        course.setMaxAge(maxAge);
        return courseRepository.save(course);
    }

    private void validateAgeRange(Integer minAge, Integer maxAge) {
        if (minAge != null && (minAge < 5 || minAge > 100))
            throw new IllegalArgumentException("Минимальный возраст должен быть от 5 до 100 лет");
        if (maxAge != null && (maxAge < 5 || maxAge > 100))
            throw new IllegalArgumentException("Максимальный возраст должен быть от 5 до 100 лет");
        if (minAge != null && maxAge != null && minAge > maxAge)
            throw new IllegalArgumentException("Минимальный возраст не может превышать максимальный");
    }

    private void checkTitle(String title, Long id) {
        if (courseRepository.existsByTitleAndIdNot(title, id))
            throw new CourseAlreadyExistsException(title);
    }

    private CourseSection getSection(Long sectionId) {
        if (sectionId == null) return null;
        return courseSectionRepository.findById(sectionId)
                .orElseThrow(() -> new CourseSectionNotFoundException(sectionId));
    }

    private String normalizeImageUrl(String imageUrl) {
        return imageUrl == null || imageUrl.isBlank() ? null : imageUrl.trim();
    }

    private Set<String> legacyLevels(String level) {
        return level == null || level.isBlank() ? Set.of() : Set.of(level);
    }

    private Set<String> normalizeKnowledgeLevels(Set<String> levels) {
        Set<String> normalized = new LinkedHashSet<>();
        if (levels != null) {
            for (String level : levels) {
                if (level == null || !LEVEL_ORDER.contains(level.trim().toUpperCase())) {
                    throw new IllegalArgumentException(
                            "Уровень должен быть BEGINNER, INTERMEDIATE или ADVANCED");
                }
                normalized.add(level.trim().toUpperCase());
            }
        }
        return LEVEL_ORDER.stream().filter(normalized::contains)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
    }

    // Сохраняю список и первый уровень для совместимости со старым API.
    private void applyKnowledgeLevels(Course course, Set<String> levels) {
        course.setKnowledgeLevels(levels);
        course.setKnowledgeLevel(levels.isEmpty() ? null : levels.iterator().next());
    }

    @Transactional
    public Course updateCourseImage(Long id, String imageUrl) {
        Course course = getCourseById(id);
        course.setImageUrl(normalizeImageUrl(imageUrl));
        return courseRepository.save(course);
    }

    // Удаляю курс вместе с уроками и заданиями, если доступ к нему ни у кого не открыт.
    public void deleteCourse(Long id) {
        cleanupService.deleteCourse(id);
    }
}
