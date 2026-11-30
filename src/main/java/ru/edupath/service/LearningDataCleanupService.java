package ru.edupath.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.Course;
import ru.edupath.entity.User;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.exception.CourseNotFoundException;
import ru.edupath.exception.LessonNotFoundException;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

// Удаляю курсы, уроки и задания вместе со всеми связанными учебными данными.
@Service
public class LearningDataCleanupService {

    @PersistenceContext
    private EntityManager entityManager;

    // Удаляю задание, историю ответов, файлы и записи в расписании.
    @Transactional
    public void deleteAssignment(Long assignmentId) {
        deleteAssignmentData(assignmentId);
        entityManager.flush();
        entityManager.clear();
    }

    // Удаляю урок со всеми заданиями, материалами и прогрессом учеников.
    @Transactional
    public void deleteLesson(Long lessonId) {
        Long exists = entityManager
                .createQuery("select count(l) from Lesson l where l.id = :id", Long.class)
                .setParameter("id", lessonId)
                .getSingleResult();

        if (exists == 0) {
            throw new LessonNotFoundException(lessonId);
        }

        deleteLessonData(lessonId);
        entityManager.flush();
        entityManager.clear();
    }

    // Удаляю курс, если ни у кого нет действующего доступа к нему.
    @Transactional
    public void deleteCourse(Long courseId) {
        Course course = entityManager.find(Course.class, courseId);

        if (course == null) {
            throw new CourseNotFoundException(courseId);
        }

        List<UserCourseAccess> activeAccesses = entityManager
                .createQuery(
                        "select a from UserCourseAccess a join fetch a.user "
                                + "where a.course.id = :id and a.enabled = true "
                                + "and a.accessUntil >= :today",
                        UserCourseAccess.class
                )
                .setParameter("id", courseId)
                .setParameter("today", LocalDate.now())
                .getResultList();

        if (!activeAccesses.isEmpty()) {
            String names = activeAccesses.stream()
                    .map(access -> describeUser(access.getUser()))
                    .distinct()
                    .collect(Collectors.joining(", "));

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Нельзя удалить курс: доступ открыт у " + names
                            + ". Сначала закройте доступ этим ученикам."
            );
        }

        List<Long> lessonIds = entityManager
                .createQuery("select l.id from Lesson l where l.course.id = :id", Long.class)
                .setParameter("id", courseId)
                .getResultList();

        for (Long lessonId : lessonIds) {
            deleteLessonData(lessonId);
        }

        deleteByCourse("StudentDeal", courseId);
        deleteByCourse("UserLearningAssignment", courseId);
        deleteByCourse("UserScheduleEntry", courseId);
        deleteByCourse("UserCourseAccess", courseId);

        entityManager
                .createQuery("update DiagnosticResult r set r.recommendedCourse = null "
                        + "where r.recommendedCourse.id = :id")
                .setParameter("id", courseId)
                .executeUpdate();

        entityManager.flush();
        entityManager.clear();

        Course managedCourse = entityManager.find(Course.class, courseId);
        if (managedCourse != null) {
            entityManager.remove(managedCourse);
        }
        entityManager.flush();
    }

    // Удаляю данные одного урока без повторных проверок.
    private void deleteLessonData(Long lessonId) {
        List<Long> assignmentIds = entityManager
                .createQuery("select a.id from Assignment a where a.lesson.id = :id", Long.class)
                .setParameter("id", lessonId)
                .getResultList();

        for (Long assignmentId : assignmentIds) {
            deleteAssignmentData(assignmentId);
        }

        deleteByField("LessonMaterial", "lesson", lessonId);
        deleteByField("LessonProgress", "lesson", lessonId);
        deleteByField("UserLearningAssignment", "lesson", lessonId);
        deleteByField("UserScheduleEntry", "lesson", lessonId);

        entityManager
                .createQuery("delete from Lesson l where l.id = :id")
                .setParameter("id", lessonId)
                .executeUpdate();
    }

    // Удаляю данные одного задания без повторных проверок.
    private void deleteAssignmentData(Long assignmentId) {
        deleteByField("AssignmentAttempt", "assignment", assignmentId);
        deleteByField("AssignmentFile", "assignment", assignmentId);
        deleteByField("AssignmentSubmissionUpload", "assignment", assignmentId);
        deleteByField("UserLearningAssignment", "assignment", assignmentId);
        deleteByField("UserScheduleEntry", "assignment", assignmentId);

        entityManager
                .createQuery("delete from Assignment a where a.id = :id")
                .setParameter("id", assignmentId)
                .executeUpdate();
    }

    private void deleteByCourse(String entityName, Long courseId) {
        deleteByField(entityName, "course", courseId);
    }

    // Удаляю записи, которые ссылаются на объект через указанное поле.
    private void deleteByField(String entityName, String field, Long id) {
        entityManager
                .createQuery("delete from " + entityName + " e where e." + field + ".id = :id")
                .setParameter("id", id)
                .executeUpdate();
    }

    // Формирую короткое описание ученика для сообщения об ошибке.
    private String describeUser(User user) {
        String name = user.getFullName() != null && !user.getFullName().isBlank()
                ? user.getFullName()
                : user.getEmail();
        return name + " (ID " + user.getId() + ")";
    }
}
