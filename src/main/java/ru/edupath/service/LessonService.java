package ru.edupath.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.edupath.entity.Course;
import ru.edupath.entity.Lesson;
import ru.edupath.exception.CourseNotFoundException;
import ru.edupath.exception.LessonNotFoundException;
import ru.edupath.exception.LessonOrderAlreadyExistsException;
import ru.edupath.repository.CourseRepository;
import ru.edupath.repository.LessonRepository;

// Создаю сервис для управления уроками.
@Service
public class LessonService {

    // Подключаю репозиторий уроков.
    private final LessonRepository lessonRepository;

    // Подключаю репозиторий курсов.
    private final CourseRepository courseRepository;

    // Подключаю сервис полного удаления учебных данных.
    private final LearningDataCleanupService cleanupService;

    // Подключаю репозитории и сервис очистки при создании сервиса.
    public LessonService(
            LessonRepository lessonRepository,
            CourseRepository courseRepository,
            LearningDataCleanupService cleanupService) {
        this.lessonRepository = lessonRepository;
        this.courseRepository = courseRepository;
        this.cleanupService = cleanupService;
    }

    // Получаю все уроки выбранного курса по порядку.
    @Transactional(readOnly = true)
    public List<Lesson> getLessonsByCourseId(Long courseId) {

        // Проверяю, существует ли курс.
        if (!courseRepository.existsById(courseId)) {
            throw new CourseNotFoundException(courseId);
        }

        // Возвращаю уроки курса по порядковым номерам.
        return lessonRepository.findAllByCourse_IdOrderByOrderNumberAsc(courseId);
    }

    // Получаю урок по ID.
    @Transactional(readOnly = true)
    public Lesson getLessonById(Long id) {
        return lessonRepository.findById(id)
                .orElseThrow(() -> new LessonNotFoundException(id));
    }

    // Создаю урок для выбранного курса.
    @Transactional
    public Lesson createLesson(
            Long courseId,
            String title,
            String description,
            Integer orderNumber,
            Integer durationMinutes,
            String videoUrl,
            String materialsUrl) {

        // Проверяю, существует ли курс.
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new CourseNotFoundException(courseId));

        // Проверяю, занят ли порядковый номер урока в этом курсе.
        if (lessonRepository.existsByCourse_IdAndOrderNumber(courseId, orderNumber)) {
            throw new LessonOrderAlreadyExistsException(courseId, orderNumber);
        }

        // Создаю новый урок.
        Lesson lesson = new Lesson();
        lesson.setTitle(title);
        lesson.setDescription(description);
        lesson.setOrderNumber(orderNumber);
        lesson.setDurationMinutes(durationMinutes);
        lesson.setVideoUrl(videoUrl);
        lesson.setMaterialsUrl(materialsUrl);
        lesson.setCourse(course);

        // Сохраняю урок в базе данных.
        return lessonRepository.save(lesson);
    }

    // Обновляю существующий урок.
    @Transactional
    public Lesson updateLesson(
            Long id,
            String title,
            String description,
            Integer orderNumber,
            Integer durationMinutes,
            String videoUrl,
            String materialsUrl) {

        // Получаю урок или сообщаю, что он не найден.
        Lesson lesson = lessonRepository.findById(id)
                .orElseThrow(() -> new LessonNotFoundException(id));

        // Получаю ID курса, к которому относится урок.
        Long courseId = lesson.getCourse().getId();

        // Проверяю, не занят ли номер другим уроком этого курса.
        if (lessonRepository.existsByCourse_IdAndOrderNumberAndIdNot(
                courseId,
                orderNumber,
                id)) {
            throw new LessonOrderAlreadyExistsException(courseId, orderNumber);
        }

        // Обновляю основные данные урока.
        lesson.setTitle(title);
        lesson.setDescription(description);
        lesson.setOrderNumber(orderNumber);
        lesson.setDurationMinutes(durationMinutes);

        // Сохраняю ссылки на видео и материалы, если переданы новые значения.
        if (videoUrl != null) {
            lesson.setVideoUrl(videoUrl);
        }
        if (materialsUrl != null) {
            lesson.setMaterialsUrl(materialsUrl);
        }

        // Сохраняю изменения.
        return lessonRepository.save(lesson);
    }

    // Удаляю урок вместе с заданиями, материалами и прогрессом учеников.
    public void deleteLesson(Long id) {
        cleanupService.deleteLesson(id);
    }
}
