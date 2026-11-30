
package ru.edupath.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.edupath.entity.Assignment;
import ru.edupath.entity.Course;
import ru.edupath.entity.Lesson;
import ru.edupath.entity.User;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.entity.UserLearningAssignment;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.AssignmentRepository;
import ru.edupath.repository.CourseRepository;
import ru.edupath.repository.LessonRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.repository.UserLearningAssignmentRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class UserLearningAssignmentService {

    private final CourseRepository courseRepository;
    private final LessonRepository lessonRepository;
    private final AssignmentRepository assignmentRepository;
    private final UserCourseAccessRepository accessRepository;
    private final UserLearningAssignmentRepository assignmentLinkRepository;

    public UserLearningAssignmentService(
            CourseRepository courseRepository,
            LessonRepository lessonRepository,
            AssignmentRepository assignmentRepository,
            UserCourseAccessRepository accessRepository,
            UserLearningAssignmentRepository assignmentLinkRepository
    ) {
        this.courseRepository = courseRepository;
        this.lessonRepository = lessonRepository;
        this.assignmentRepository = assignmentRepository;
        this.accessRepository = accessRepository;
        this.assignmentLinkRepository = assignmentLinkRepository;
    }

    // Назначаю урок ученикам с действующим доступом к выбранному курсу.
    @Transactional
    public Result assignLesson(
            Long courseId,
            Long lessonId,
            LocalDateTime dueAt
    ) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Курс не найден"));

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Урок не найден"));

        if (lesson.getCourse() == null
                || !lesson.getCourse().getId().equals(courseId)) {
            throw new IllegalArgumentException(
                    "Урок не относится к выбранному курсу"
            );
        }

        int created = 0;
        int skipped = 0;

        for (UserCourseAccess access : getActiveAccesses(courseId)) {
            User student = access.getUser();

            if (student == null
                    || student.getRole() != UserRole.STUDENT) {
                continue;
            }

            if (assignmentLinkRepository.existsByUser_IdAndLesson_Id(
                    student.getId(), lessonId)) {
                skipped++;
                continue;
            }

            UserLearningAssignment item = new UserLearningAssignment();
            item.setUser(student);
            item.setCourse(course);
            item.setLesson(lesson);
            item.setAssignment(null);
            item.setDueAt(dueAt);
            item.setStatus("ASSIGNED");
            item.setAssignedAt(LocalDateTime.now());
            item.setUpdatedAt(LocalDateTime.now());

            assignmentLinkRepository.save(item);
            created++;
        }

        return new Result(courseId, lessonId, null, created, skipped);
    }

    // Назначаю конкретное задание, не создавая дубликатов.
    @Transactional
    public Result assignAssignment(
            Long courseId,
            Long assignmentId,
            LocalDateTime dueAt
    ) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Курс не найден"));

        Assignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Задание не найдено"));

        Lesson lesson = assignment.getLesson();

        if (lesson == null
                || lesson.getCourse() == null
                || !lesson.getCourse().getId().equals(courseId)) {
            throw new IllegalArgumentException(
                    "Задание не относится к выбранному курсу"
            );
        }

        int created = 0;
        int skipped = 0;

        for (UserCourseAccess access : getActiveAccesses(courseId)) {
            User student = access.getUser();

            if (student == null
                    || student.getRole() != UserRole.STUDENT) {
                continue;
            }

            if (assignmentLinkRepository
                    .existsByUser_IdAndAssignment_Id(
                            student.getId(), assignmentId)) {
                skipped++;
                continue;
            }

            UserLearningAssignment item = new UserLearningAssignment();
            item.setUser(student);
            item.setCourse(course);

            // Не связываю запись отдельного задания с полем lesson:
            // урок задания уже доступен через assignment.getLesson().
            // Так уникальность назначений уроков не блокирует
            // назначение нескольких заданий из одного урока.
            item.setLesson(null);
            item.setAssignment(assignment);

            item.setDueAt(dueAt);
            item.setStatus("ASSIGNED");
            item.setAssignedAt(LocalDateTime.now());
            item.setUpdatedAt(LocalDateTime.now());

            assignmentLinkRepository.save(item);
            created++;
        }

        return new Result(courseId, null, assignmentId, created, skipped);
    }

    // Получаю доступы, действующие включительно до конца московской даты.
    private List<UserCourseAccess> getActiveAccesses(Long courseId) {
        LocalDate today = LocalDate.now(
                ZoneId.of("Europe/Moscow")
        );

        return accessRepository
                .findAllByCourse_IdAndEnabledTrueAndAccessUntilGreaterThanEqual(
                        courseId,
                        today
                );
    }

    // Возвращаю количество созданных и пропущенных назначений.
    public record Result(
            Long courseId,
            Long lessonId,
            Long assignmentId,
            int created,
            int skipped
    ) {
    }
}
