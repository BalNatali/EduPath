package ru.edupath.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.entity.Assignment;
import ru.edupath.dto.AssignmentAttemptResponse;
import ru.edupath.entity.Course;
import ru.edupath.entity.Lesson;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.entity.UserScheduleEntry;
import ru.edupath.repository.AssignmentRepository;
import ru.edupath.repository.AssignmentAttemptRepository;
import ru.edupath.repository.CourseRepository;
import ru.edupath.repository.LessonRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.repository.UserScheduleEntryRepository;
import ru.edupath.service.StudentDealService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

// Управляю назначениями обучения и персональным расписанием пользователей.
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserLearningController {

    private static final ZoneId MOSCOW_ZONE =
            ZoneId.of("Europe/Moscow");

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final LessonRepository lessonRepository;
    private final AssignmentRepository assignmentRepository;
    private final AssignmentAttemptRepository attemptRepository;
    private final UserCourseAccessRepository accessRepository;
    private final UserScheduleEntryRepository scheduleRepository;
    private final StudentDealService studentDealService;

    public AdminUserLearningController(
            UserRepository userRepository,
            CourseRepository courseRepository,
            LessonRepository lessonRepository,
            AssignmentRepository assignmentRepository,
            AssignmentAttemptRepository attemptRepository,
            UserCourseAccessRepository accessRepository,
            UserScheduleEntryRepository scheduleRepository,
            StudentDealService studentDealService
    ) {
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
        this.lessonRepository = lessonRepository;
        this.assignmentRepository = assignmentRepository;
        this.attemptRepository = attemptRepository;
        this.accessRepository = accessRepository;
        this.scheduleRepository = scheduleRepository;
        this.studentDealService = studentDealService;
    }

    // Получаю ученика, для которого настраиваю обучение.
    private User getStudent(Long userId) {
        User student = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ученик не найден"
                ));

        if (!student.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Ученик не найден"
            );
        }

        return student;
    }

    // Получаю курс из каталога.
    private Course getCourse(Long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Курс не найден"
                ));
    }

    // Получаю урок и проверяю его существование.
    private Lesson getLesson(Long lessonId) {
        if (lessonId == null) {
            return null;
        }

        return lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Урок не найден"
                ));
    }

    // Получаю задание и проверяю его существование.
    private Assignment getAssignment(Long assignmentId) {
        if (assignmentId == null) {
            return null;
        }

        return assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Задание не найдено"
                ));
    }

    // Проверяю, что курс, урок и задание связаны правильно.
    private void validateScheduleLinks(
            Course course,
            Lesson lesson,
            Assignment assignment
    ) {
        if (lesson != null && course != null
                && (lesson.getCourse() == null
                || !lesson.getCourse().getId().equals(course.getId()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Выбранный урок относится к другому курсу"
            );
        }

        if (assignment != null && lesson == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Для задания необходимо указать урок"
            );
        }

        if (assignment != null
                && (assignment.getLesson() == null
                || !assignment.getLesson().getId().equals(lesson.getId()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Выбранное задание относится к другому уроку"
            );
        }
    }

    // Ищу курсы по введённой части названия.
    @GetMapping("/courses/search")
    public List<CourseOption> searchCourses(
            @RequestParam(required = false, defaultValue = "") String q
    ) {
        return courseRepository
                .findAllByTitleContainingIgnoreCaseOrderByTitleAsc(q.trim())
                .stream()
                .map(course -> new CourseOption(
                        course.getId(),
                        course.getTitle(),
                        course.getDescription(),
                        course.getImageUrl()
                ))
                .toList();
    }

    // Ищу уроки по названию только внутри выбранного курса.
    @GetMapping("/courses/{courseId}/lessons/search")
    public List<LessonOption> searchLessons(
            @PathVariable Long courseId,
            @RequestParam(required = false, defaultValue = "") String q
    ) {
        getCourse(courseId);

        return lessonRepository
                .findAllByCourse_IdAndTitleContainingIgnoreCaseOrderByOrderNumberAsc(
                        courseId,
                        q.trim()
                )
                .stream()
                .map(lesson -> new LessonOption(
                        lesson.getId(),
                        lesson.getTitle(),
                        lesson.getDescription(),
                        lesson.getOrderNumber()
                ))
                .toList();
    }

    // Ищу задания по названию только внутри выбранного урока.
    @GetMapping("/lessons/{lessonId}/assignments/search")
    public List<AssignmentOption> searchAssignments(
            @PathVariable Long lessonId,
            @RequestParam(required = false, defaultValue = "") String q
    ) {
        getLesson(lessonId);

        return assignmentRepository
                .findByLessonIdAndTitleContainingIgnoreCaseOrderByOrderNumberAsc(
                        lessonId,
                        q.trim()
                )
                .stream()
                .map(assignment -> new AssignmentOption(
                        assignment.getId(),
                        assignment.getTitle(),
                        assignment.getDescription(),
                        assignment.getOrderNumber()
                ))
                .toList();
    }

    // Получаю историю курсов пользователя.
    @GetMapping("/{userId}/course-access")
    public List<CourseAccessResponse> getCourseAccess(
            @PathVariable Long userId
    ) {
        getStudent(userId);

        return accessRepository
                .findAllByUser_IdOrderByUpdatedAtDesc(userId)
                .stream()
                .map(this::toCourseAccessResponse)
                .toList();
    }

    // Выдаю курс или обновляю доступ и синхронизирую карточку ученика.
    @PostMapping("/{userId}/course-access")
    @Transactional
    public CourseAccessResponse grantCourseAccess(
            @PathVariable Long userId,
            @Valid @RequestBody GrantCourseAccessRequest request
    ) {
        User user = getStudent(userId);
        Course course = getCourse(request.courseId());

        UserCourseAccess access = accessRepository
                .findByUser_IdAndCourse_Id(userId, request.courseId())
                .orElseGet(UserCourseAccess::new);

        access.setUser(user);
        access.setCourse(course);
        access.setAccessUntil(request.accessUntil());
        access.setEnabled(request.enabled() == null || request.enabled());
        access.setNote(normalizeText(request.note()));

        UserCourseAccess savedAccess = accessRepository.save(access);

        // Создаю или обновляю отдельную карточку именно для этого курса.
        studentDealService.syncFromAccess(savedAccess);

        return toCourseAccessResponse(savedAccess);
    }

    // Меняю срок действия или статус доступа и обновляю воронку.
    @PutMapping("/{userId}/course-access/{accessId}")
    @Transactional
    public CourseAccessResponse updateCourseAccess(
            @PathVariable Long userId,
            @PathVariable Long accessId,
            @Valid @RequestBody UpdateCourseAccessRequest request
    ) {
        getStudent(userId);

        UserCourseAccess access = accessRepository.findById(accessId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Запись доступа не найдена"
                ));

        if (access.getUser() == null
                || !access.getUser().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Запись доступа не найдена у этого пользователя"
            );
        }

        access.setAccessUntil(request.accessUntil());
        access.setEnabled(request.enabled());
        access.setNote(normalizeText(request.note()));

        UserCourseAccess savedAccess = accessRepository.save(access);

        // При продлении возвращаю карточку к активному этапу по сроку.
        // При ручном отключении переношу карточку в «Апсейл».
        studentDealService.syncFromAccess(savedAccess);

        return toCourseAccessResponse(savedAccess);
    }

    // Формирую данные о доступе к курсу.
    private CourseAccessResponse toCourseAccessResponse(
            UserCourseAccess access
    ) {
        LocalDate todayInMoscow = LocalDate.now(MOSCOW_ZONE);

        boolean currentlyAvailable = access.isEnabled()
                && access.getAccessUntil() != null
                && !todayInMoscow.isAfter(access.getAccessUntil());

        return new CourseAccessResponse(
                access.getId(),
                access.getUser().getId(),
                access.getCourse().getId(),
                access.getCourse().getTitle(),
                access.getAccessUntil(),
                access.isEnabled(),
                currentlyAvailable,
                access.getNote(),
                access.getCreatedAt(),
                access.getUpdatedAt()
        );
    }

    // Получаю историю всех ответов конкретного пользователя для его карточки в админке.
    @GetMapping("/{userId}/assignment-attempts")
    @Transactional(readOnly = true)
    public List<AssignmentAttemptResponse> getAssignmentAttempts(
            @PathVariable Long userId
    ) {
        User student = getStudent(userId);

        return attemptRepository
                .findAllByUser_IdOrderByAttemptedAtDesc(student.getId())
                .stream()
                .map(attempt -> {
                    Assignment assignment = attempt.getAssignment();
                    Lesson lesson = assignment.getLesson();

                    return new AssignmentAttemptResponse(
                            attempt.getId(),
                            assignment.getId(),
                            assignment.getTitle(),
                            lesson.getId(),
                            lesson.getTitle(),
                            attempt.getSubmittedAnswer(),
                            attempt.isCorrect(),
                            attempt.getAttemptedAt(),
                            attempt.getReviewStatus(),
                            attempt.getTeacherComment(),
                            attempt.getTeacherGrade(),
                            attempt.getReviewedAt(),
                            attempt.getReviewedBy(),
                            student.getId(),
                            student.getFullName()
                    );
                })
                .toList();
    }

    // Получаю персональное расписание пользователя.
    @GetMapping("/{userId}/schedule")
    public List<ScheduleResponse> getSchedule(
            @PathVariable Long userId
    ) {
        getStudent(userId);

        return scheduleRepository
                .findAllByUser_IdOrderByScheduledDateAscStartTimeAsc(userId)
                .stream()
                .map(this::toScheduleResponse)
                .toList();
    }

    // Создаю запись в персональном расписании.
    @PostMapping("/{userId}/schedule")
    @Transactional
    public ScheduleResponse createScheduleEntry(
            @PathVariable Long userId,
            @Valid @RequestBody ScheduleRequest request
    ) {
        User user = getStudent(userId);

        Course course = request.courseId() == null
                ? null
                : getCourse(request.courseId());

        Lesson lesson = getLesson(request.lessonId());
        Assignment assignment = getAssignment(request.assignmentId());

        validateScheduleLinks(course, lesson, assignment);
        validateScheduleTimes(request.startTime(), request.endTime());

        UserScheduleEntry entry = new UserScheduleEntry();
        entry.setUser(user);

        applyScheduleRequest(entry, request, course, lesson, assignment);

        return toScheduleResponse(scheduleRepository.save(entry));
    }

    // Редактирую запись расписания конкретного пользователя.
    @PutMapping("/{userId}/schedule/{entryId}")
    @Transactional
    public ScheduleResponse updateScheduleEntry(
            @PathVariable Long userId,
            @PathVariable Long entryId,
            @Valid @RequestBody ScheduleRequest request
    ) {
        getStudent(userId);

        UserScheduleEntry entry = scheduleRepository.findById(entryId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Запись расписания не найдена"
                ));

        if (entry.getUser() == null
                || !entry.getUser().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Запись расписания не найдена у этого пользователя"
            );
        }

        Course course = request.courseId() == null
                ? null
                : getCourse(request.courseId());

        Lesson lesson = getLesson(request.lessonId());
        Assignment assignment = getAssignment(request.assignmentId());

        validateScheduleLinks(course, lesson, assignment);
        validateScheduleTimes(request.startTime(), request.endTime());

        applyScheduleRequest(entry, request, course, lesson, assignment);

        return toScheduleResponse(scheduleRepository.save(entry));
    }

    // Удаляю событие только из расписания указанного пользователя.
    @DeleteMapping("/{userId}/schedule/{entryId}")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteScheduleEntry(
            @PathVariable Long userId,
            @PathVariable Long entryId
    ) {
        getStudent(userId);

        UserScheduleEntry entry = scheduleRepository.findById(entryId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Запись расписания не найдена"
                ));

        if (entry.getUser() == null
                || !entry.getUser().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Запись расписания не найдена у этого пользователя"
            );
        }

        scheduleRepository.delete(entry);
    }

    // Обновляю запись расписания значениями из запроса.
    private void applyScheduleRequest(
            UserScheduleEntry entry,
            ScheduleRequest request,
            Course course,
            Lesson lesson,
            Assignment assignment
    ) {
        entry.setCourse(course);
        entry.setLesson(lesson);
        entry.setAssignment(assignment);
        entry.setTitle(request.title().trim());
        entry.setDescription(normalizeText(request.description()));
        entry.setScheduledDate(request.scheduledDate());
        entry.setStartTime(request.startTime());
        entry.setEndTime(request.endTime());
        entry.setEnabled(request.enabled() == null || request.enabled());
    }

    // Проверяю правильность временного интервала.
    private void validateScheduleTimes(
            LocalTime startTime,
            LocalTime endTime
    ) {
        if (startTime != null && endTime != null
                && endTime.isBefore(startTime)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Время окончания не может быть раньше времени начала"
            );
        }
    }

    // Формирую данные записи для интерфейса.
    private ScheduleResponse toScheduleResponse(UserScheduleEntry entry) {
        return new ScheduleResponse(
                entry.getId(),
                entry.getUser().getId(),
                entry.getCourse() == null ? null : entry.getCourse().getId(),
                entry.getCourse() == null ? null : entry.getCourse().getTitle(),
                entry.getLesson() == null ? null : entry.getLesson().getId(),
                entry.getLesson() == null ? null : entry.getLesson().getTitle(),
                entry.getAssignment() == null ? null : entry.getAssignment().getId(),
                entry.getAssignment() == null ? null : entry.getAssignment().getTitle(),
                entry.getTitle(),
                entry.getDescription(),
                entry.getScheduledDate(),
                entry.getStartTime(),
                entry.getEndTime(),
                entry.isEnabled(),
                entry.getCreatedAt(),
                entry.getUpdatedAt()
        );
    }

    // Привожу необязательный текст к единому виду.
    private String normalizeText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public record CourseOption(
            Long id,
            String title,
            String description,
            String imageUrl
    ) {}

    public record LessonOption(
            Long id,
            String title,
            String description,
            Integer orderNumber
    ) {}

    public record AssignmentOption(
            Long id,
            String title,
            String description,
            Integer orderNumber
    ) {}

    public record GrantCourseAccessRequest(
            @NotNull Long courseId,
            @NotNull LocalDate accessUntil,
            Boolean enabled,
            @Size(max = 1000) String note
    ) {}

    public record UpdateCourseAccessRequest(
            @NotNull LocalDate accessUntil,
            boolean enabled,
            @Size(max = 1000) String note
    ) {}

    public record CourseAccessResponse(
            Long id,
            Long userId,
            Long courseId,
            String courseTitle,
            LocalDate accessUntil,
            boolean enabled,
            boolean currentlyAvailable,
            String note,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record ScheduleRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String description,
            @NotNull LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime,
            Long courseId,
            Long lessonId,
            Long assignmentId,
            Boolean enabled
    ) {}

    public record ScheduleResponse(
            Long id,
            Long userId,
            Long courseId,
            String courseTitle,
            Long lessonId,
            String lessonTitle,
            Long assignmentId,
            String assignmentTitle,
            String title,
            String description,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime,
            boolean enabled,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}