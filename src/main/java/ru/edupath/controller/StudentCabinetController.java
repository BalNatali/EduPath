package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.Course;
import ru.edupath.entity.Lesson;
import ru.edupath.entity.LessonProgress;
import ru.edupath.entity.User;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.entity.UserRole;
import ru.edupath.entity.UserScheduleEntry;
import ru.edupath.repository.LessonProgressRepository;
import ru.edupath.repository.LessonRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.repository.UserScheduleEntryRepository;
import ru.edupath.service.AdaptiveScheduleService;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

// Возвращаю личному кабинету реальные курсы, сроки доступа и расписание пользователя.
@RestController
@RequestMapping("/api/profile")
public class StudentCabinetController {

    private static final ZoneId MOSCOW_ZONE = ZoneId.of("Europe/Moscow");

    private final UserRepository userRepository;
    private final UserCourseAccessRepository accessRepository;
    private final UserScheduleEntryRepository scheduleRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository progressRepository;
    private final AdaptiveScheduleService adaptiveScheduleService;

    public StudentCabinetController(
            UserRepository userRepository,
            UserCourseAccessRepository accessRepository,
            UserScheduleEntryRepository scheduleRepository,
            LessonRepository lessonRepository,
            LessonProgressRepository progressRepository,
            AdaptiveScheduleService adaptiveScheduleService
    ) {
        this.userRepository = userRepository;
        this.accessRepository = accessRepository;
        this.scheduleRepository = scheduleRepository;
        this.lessonRepository = lessonRepository;
        this.progressRepository = progressRepository;
        this.adaptiveScheduleService = adaptiveScheduleService;
    }

    // Определяю пользователя только по текущей авторизации.
    private User currentUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо войти в аккаунт"
            );
        }

        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Пользователь не найден"
                ));
    }

    // Проверяю, что родитель запрашивает данные только собственного ребёнка.
    private User childForParent(User parent, Long studentId) {
        if (parent.getRole() != UserRole.PARENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Данные детей доступны только родителю"
            );
        }

        User child = userRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ученик не найден"
                ));

        if ((child.getRole() != UserRole.STUDENT
                && child.getRole() != UserRole.ADULT_STUDENT)
                || child.getParent() == null
                || !child.getParent().getId().equals(parent.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Нет доступа к данным этого ученика"
            );
        }

        return child;
    }

    // Получаю курсы и сроки доступа текущего пользователя.
    @GetMapping("/my-courses")
    @Transactional(readOnly = true)
    public List<CourseCard> myCourses(Authentication authentication) {
        User user = currentUser(authentication);

        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Личные курсы доступны ученику или администратору"
            );
        }

        return coursesFor(user);
    }

    // Получаю курсы ребёнка для родительского кабинета.
    @GetMapping("/children/{studentId}/courses")
    @Transactional(readOnly = true)
    public List<CourseCard> childCourses(
            @PathVariable Long studentId,
            Authentication authentication
    ) {
        User parent = currentUser(authentication);
        return coursesFor(childForParent(parent, studentId));
    }

    // Получаю расписание текущего пользователя.
    @GetMapping("/schedule")
    @Transactional(readOnly = true)
    public List<ScheduleCard> mySchedule(Authentication authentication) {
        User user = currentUser(authentication);

        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Личное расписание доступно ученику или администратору"
            );
        }

        return scheduleFor(user);
    }

    // Получаю расписание ребёнка для родительского кабинета.
    @GetMapping("/children/{studentId}/schedule")
    @Transactional(readOnly = true)
    public List<ScheduleCard> childSchedule(
            @PathVariable Long studentId,
            Authentication authentication
    ) {
        User parent = currentUser(authentication);
        return scheduleFor(childForParent(parent, studentId));
    }

    // Формирую карточки курсов на основании назначений конкретному пользователю.
    private List<CourseCard> coursesFor(User user) {
        LocalDate today = LocalDate.now(MOSCOW_ZONE);

        return accessRepository.findAllByUser_IdOrderByUpdatedAtDesc(user.getId())
                .stream()
                .filter(access -> access.isEnabled()
                        && access.getAccessUntil() != null
                        && !access.getAccessUntil().isBefore(today))
                .sorted(Comparator.comparing(
                        UserCourseAccess::getUpdatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .map(access -> toCourseCard(user, access, today))
                .toList();
    }

    // Считаю прогресс и выбираю следующий незавершённый урок курса.
    private CourseCard toCourseCard(
            User user,
            UserCourseAccess access,
            LocalDate today
    ) {
        Course course = access.getCourse();

        List<Lesson> lessons =
                lessonRepository.findAllByCourse_IdOrderByOrderNumberAsc(
                        course.getId()
                );

        List<LessonProgress> progress =
                progressRepository
                        .findAllByUser_IdAndLesson_Course_IdOrderByUpdatedAtDesc(
                                user.getId(),
                                course.getId()
                        );

        List<Long> completedIds = progress.stream()
                .filter(item -> "COMPLETED".equalsIgnoreCase(item.getStatus()))
                .map(item -> item.getLesson().getId())
                .distinct()
                .toList();

        int completed = completedIds.size();

        Lesson nextLesson = lessons.stream()
                .filter(lesson -> !completedIds.contains(lesson.getId()))
                .findFirst()
                .orElse(null);

        // Нахожу уроки, в которых ученик уже проявил учебную активность.
        List<Long> startedLessonIds = progress.stream()
                .filter(item -> item.getLesson() != null)
                .filter(item ->
                        "IN_PROGRESS".equalsIgnoreCase(item.getStatus())
                                || item.getStartedAt() != null
                                || item.isVideoWatched()
                                || (item.getAttempts() != null && item.getAttempts() > 0)
                )
                .map(item -> item.getLesson().getId())
                .distinct()
                .toList();

        // Сначала предлагаю продолжить начатый урок, иначе выбираю первый непройденный.
        Lesson resumeLesson = lessons.stream()
                .filter(lesson -> !completedIds.contains(lesson.getId()))
                .filter(lesson -> startedLessonIds.contains(lesson.getId()))
                .findFirst()
                .orElse(nextLesson);

        boolean resumeLessonStarted = resumeLesson != null
                && startedLessonIds.contains(resumeLesson.getId());

        boolean currentlyAvailable = access.isEnabled()
                && access.getAccessUntil() != null
                && !access.getAccessUntil().isBefore(today);

        int percentage = lessons.isEmpty()
                ? 0
                : (int) Math.round(
                Math.min(completed, lessons.size())
                        * 100.0 / lessons.size()
        );

        return new CourseCard(
                access.getId(),
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                course.getImageUrl(),
                access.getAccessUntil(),
                access.isEnabled(),
                currentlyAvailable,
                lessons.size(),
                Math.min(completed, lessons.size()),
                percentage,
                nextLesson == null ? null : nextLesson.getId(),
                nextLesson == null ? null : nextLesson.getTitle(),
                resumeLesson == null ? null : resumeLesson.getId(),
                resumeLesson == null ? null : resumeLesson.getTitle(),
                resumeLessonStarted
        );
    }

    // Возвращаю только включённые события и не отдаю JPA-сущности напрямую.
    private List<ScheduleCard> scheduleFor(User user) {
        // Проверяю пропущенные занятия и пересобираю будущую часть расписания.
        adaptiveScheduleService.rebuildIfOverdue(user);

        return scheduleRepository
                .findAllByUser_IdOrderByScheduledDateAscStartTimeAsc(user.getId())
                .stream()
                .filter(UserScheduleEntry::isEnabled)
                .map(entry -> new ScheduleCard(
                        entry.getId(),
                        entry.getTitle(),
                        entry.getDescription(),
                        entry.getScheduledDate(),
                        entry.getStartTime(),
                        entry.getEndTime(),
                        entry.getCourse() == null
                                ? null : entry.getCourse().getId(),
                        entry.getCourse() == null
                                ? null : entry.getCourse().getTitle(),
                        entry.getLesson() == null
                                ? null : entry.getLesson().getId(),
                        entry.getLesson() == null
                                ? null : entry.getLesson().getTitle(),
                        entry.getAssignment() == null
                                ? null : entry.getAssignment().getId(),
                        entry.isGenerated(),
                        entry.getType(),
                        entry.getReason()
                ))
                .toList();
    }

    // Описываю данные курса для личного кабинета.
    public record CourseCard(
            Long accessId,
            Long courseId,
            String title,
            String description,
            String imageUrl,
            LocalDate accessUntil,
            boolean enabled,
            boolean available,
            int totalLessons,
            int completedLessons,
            int progressPercent,
            Long nextLessonId,
            String nextLessonTitle,
            Long resumeLessonId,
            String resumeLessonTitle,
            boolean resumeLessonStarted
    ) {
    }

    // Описываю событие расписания для личного кабинета.
    public record ScheduleCard(
            Long id,
            String title,
            String description,
            LocalDate scheduledDate,
            java.time.LocalTime startTime,
            java.time.LocalTime endTime,
            Long courseId,
            String courseTitle,
            Long lessonId,
            String lessonTitle,
            Long assignmentId,
            boolean generated,
            String type,
            String reason
    ) {
    }
}