
package ru.edupath.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ru.edupath.dto.LessonProgressRequest;
import ru.edupath.dto.LessonProgressResponse;
import ru.edupath.dto.ProgressSummaryResponse;
import ru.edupath.entity.Lesson;
import ru.edupath.entity.LessonProgress;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.LessonProgressRepository;
import ru.edupath.repository.LessonRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.util.UserTimeZone;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Управляю учебным прогрессом и начислением игрового опыта.
@Service
public class LessonProgressService {

    private static final Set<String> ALLOWED_STATUSES =
            Set.of("NOT_STARTED", "IN_PROGRESS", "COMPLETED");

    private final LessonProgressRepository progressRepository;
    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;
    private final StudentDealService studentDealService;
    private final UserCourseAccessRepository accessRepository;
    private final GamificationService gamificationService;
    private final AchievementService achievementService;

    private final AdaptiveScheduleService adaptiveScheduleService;
    public LessonProgressService(
            LessonProgressRepository progressRepository,
            LessonRepository lessonRepository,
            UserRepository userRepository,
            StudentDealService studentDealService,
            UserCourseAccessRepository accessRepository,
            GamificationService gamificationService,
            AchievementService achievementService,
            AdaptiveScheduleService adaptiveScheduleService
    ) {
        this.progressRepository = progressRepository;
        this.lessonRepository = lessonRepository;
        this.userRepository = userRepository;
        this.studentDealService = studentDealService;
        this.accessRepository = accessRepository;
        this.gamificationService = gamificationService;
        this.achievementService = achievementService;
        this.adaptiveScheduleService = adaptiveScheduleService;
    }

    // Нахожу пользователя по email из данных авторизации.
    private User getCurrentUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Пользователь не найден"
                ));
    }

    // Проверяю, что текущий пользователь является учеником.
    private User getCurrentStudent(String email) {
        User user = getCurrentUser(email);

        if (!user.getRole().canAccessLearnerCabinet()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Эта операция доступна только ученику"
            );
        }

        return user;
    }

    // Сохраняю прогресс и проверяю завершение курса.
    @Transactional
    public LessonProgress updateProgress(
            String email,
            Long lessonId,
            LessonProgressRequest request
    ) {
        User student = getCurrentStudent(email);

        if (request.getStatus() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Укажи статус урока"
            );
        }

        String status = request.getStatus()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!ALLOWED_STATUSES.contains(status)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Недопустимый статус урока"
            );
        }

        // Разрешаю завершать урок без отдельной передачи баллов.
        Integer requestedScore = request.getScore() == null
                ? 0
                : request.getScore();

        if (requestedScore < 0 || requestedScore > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Укажи баллы от 0 до 100"
            );
        }

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Урок не найден"
                ));

        // Проверяю действующий доступ ученика к курсу урока.
        boolean hasAccess = student.getRole() == UserRole.ADMIN
                || (lesson.getCourse() != null
                && accessRepository.findByUser_IdAndCourse_Id(
                        student.getId(),
                        lesson.getCourse().getId()
                )
                .filter(access ->
                        access.isEnabled()
                                && access.getAccessUntil() != null
                                && !access.getAccessUntil().isBefore(
                                UserTimeZone.today(student)
                        )
                )
                .isPresent());

        if (!hasAccess) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Нет действующего доступа к курсу этого урока"
            );
        }

        LessonProgress progress = progressRepository
                .findByUser_IdAndLesson_Id(student.getId(), lessonId)
                .orElseGet(() -> {
                    LessonProgress newProgress = new LessonProgress();
                    newProgress.setUser(student);
                    newProgress.setLesson(lesson);
                    return newProgress;
                });

        LocalDateTime now = LocalDateTime.now();

        if (progress.getStartedAt() == null
                && !"NOT_STARTED".equals(status)) {
            progress.setStartedAt(now);
        }

        // Проверяю, завершается ли урок впервые.
        boolean firstCompletion =
                "COMPLETED".equals(status)
                        && progress.getCompletedAt() == null;

        progress.setStatus(status);
        progress.setScore(Math.max(progress.getScore(), requestedScore));
        progress.setAttempts(progress.getAttempts() + 1);
        progress.setUpdatedAt(now);

        // Сохраняю дату первого завершения и не стираю её при повторных попытках.
        if (firstCompletion) {
            progress.setCompletedAt(now);
        }

        LessonProgress savedProgress = progressRepository.save(progress);

        // Начисляю XP только при первом завершении конкретного урока.
        if (firstCompletion) {
            gamificationService.recordLessonCompletion(student);
            // Сразу проверяю достижения за завершённые уроки и курсы.
            achievementService.checkLessonAchievements(student);
        }

        // Убираю автоматически запланированное занятие после завершения урока.
        if ("COMPLETED".equals(status)) {
            adaptiveScheduleService.rebuildIfConfigured(student);
        }

        // Проверяю все уроки курса, к которому относится текущий урок.
        if (lesson.getCourse() != null) {
            studentDealService.syncCourseCompletion(
                    student.getId(),
                    lesson.getCourse().getId()
            );
        }

        return savedProgress;
    }

    // Фиксирую начало работы с уроком без увеличения числа попыток и начисления XP.
    @Transactional
    public void recordLessonStarted(String email, Long lessonId) {
        User student = getCurrentStudent(email);

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Урок не найден"
                ));

        // Проверяю действующий доступ ученика к курсу урока.
        boolean hasAccess = student.getRole() == UserRole.ADMIN
                || (lesson.getCourse() != null
                && accessRepository.findByUser_IdAndCourse_Id(
                        student.getId(),
                        lesson.getCourse().getId()
                )
                .filter(access ->
                        access.isEnabled()
                                && access.getAccessUntil() != null
                                && !access.getAccessUntil().isBefore(
                                UserTimeZone.today(student)
                        )
                )
                .isPresent());

        if (!hasAccess) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Нет действующего доступа к курсу этого урока"
            );
        }

        // Получаю или создаю запись прогресса по текущему уроку.
        LessonProgress progress = progressRepository
                .findByUser_IdAndLesson_Id(student.getId(), lessonId)
                .orElseGet(() -> {
                    LessonProgress created = new LessonProgress();
                    created.setUser(student);
                    created.setLesson(lesson);
                    return created;
                });

        LocalDateTime now = LocalDateTime.now();

        // Не возвращаю завершённый урок в статус начатого.
        if (!"COMPLETED".equalsIgnoreCase(progress.getStatus())) {
            progress.setStatus("IN_PROGRESS");
        }

        if (progress.getStartedAt() == null) {
            progress.setStartedAt(now);
        }

        progress.setUpdatedAt(now);
        progressRepository.save(progress);
    }

    // Засчитываю просмотр видео как учебную активность без начисления XP.
    @Transactional
    public void recordVideoActivity(String email, Long lessonId) {
        User student = getCurrentStudent(email);

        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Урок не найден"
                ));

        // Проверяю действующий доступ ученика к курсу урока.
        boolean hasAccess = student.getRole() == UserRole.ADMIN
                || (lesson.getCourse() != null
                && accessRepository.findByUser_IdAndCourse_Id(
                        student.getId(),
                        lesson.getCourse().getId()
                )
                .filter(access ->
                        access.isEnabled()
                                && access.getAccessUntil() != null
                                && !access.getAccessUntil().isBefore(
                                UserTimeZone.today(student)
                        )
                )
                .isPresent());

        if (!hasAccess) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Нет действующего доступа к курсу этого урока"
            );
        }

        // Фиксирую учебную активность без начисления опыта.
        // Получаю или создаю отдельную запись прогресса по этому уроку.
        LessonProgress progress = progressRepository
                .findByUser_IdAndLesson_Id(student.getId(), lessonId)
                .orElseGet(() -> {
                    LessonProgress created = new LessonProgress();
                    created.setUser(student);
                    created.setLesson(lesson);
                    return created;
                });

        // Сохраняю просмотр только при первом достижении порога.
        if (!progress.isVideoWatched()) {
            progress.setVideoWatched(true);
            progress.setUpdatedAt(LocalDateTime.now());
            progressRepository.save(progress);

            // Учитываю учебную активность без начисления опыта.
            gamificationService.recordLearningActivity(student);
        }
    }

    // Возвращаю прогресс только текущего ученика.
    @Transactional(readOnly = true)
    public List<LessonProgressResponse> getMyProgress(String email) {
        User student = getCurrentStudent(email);

        return progressRepository
                .findAllByUser_IdOrderByUpdatedAtDesc(student.getId())
                .stream()
                .map(LessonProgressResponse::new)
                .toList();
    }

    // Разрешаю родителю просматривать прогресс своего ребёнка.
    @Transactional(readOnly = true)
    public List<LessonProgressResponse> getChildProgress(
            String email,
            Long studentId
    ) {
        User parent = getCurrentUser(email);

        if (parent.getRole() != UserRole.PARENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Просматривать прогресс ребёнка может только родитель"
            );
        }

        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ученик не найден"
                ));

        if (student.getRole() != UserRole.STUDENT
                || student.getParent() == null
                || !student.getParent().getId().equals(parent.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Нет доступа к прогрессу этого ученика"
            );
        }

        return progressRepository
                .findAllByUser_IdOrderByUpdatedAtDesc(student.getId())
                .stream()
                .map(LessonProgressResponse::new)
                .toList();
    }

    // Рассчитываю сводную статистику обучения ученика.
    @Transactional(readOnly = true)
    public ProgressSummaryResponse getProgressSummary(String email) {
        User student = getCurrentStudent(email);

        List<LessonProgress> progressList = progressRepository
                .findAllByUser_IdOrderByUpdatedAtDesc(student.getId());

        long totalLessons = lessonRepository.count();

        long startedLessons = progressList.stream()
                .filter(progress -> progress.getStartedAt() != null)
                .count();

        long completedLessons = progressList.stream()
                .filter(progress -> "COMPLETED".equals(progress.getStatus()))
                .count();

        double averageScore = progressList.isEmpty()
                ? 0.0
                : progressList.stream()
                .mapToInt(LessonProgress::getScore)
                .average()
                .orElse(0.0);

        double completionPercentage = totalLessons == 0
                ? 0.0
                : completedLessons * 100.0 / totalLessons;

        return new ProgressSummaryResponse(
                totalLessons,
                startedLessons,
                completedLessons,
                Math.round(averageScore * 100.0) / 100.0,
                Math.round(completionPercentage * 100.0) / 100.0
        );
    }
}
