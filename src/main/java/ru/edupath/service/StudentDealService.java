package ru.edupath.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.Lesson;
import ru.edupath.entity.LessonProgress;
import ru.edupath.entity.StudentDeal;
import ru.edupath.entity.UserCourseAccess;
import ru.edupath.repository.LessonProgressRepository;
import ru.edupath.repository.LessonRepository;
import ru.edupath.repository.StudentDealRepository;
import ru.edupath.repository.UserCourseAccessRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

// Синхронизирую воронку учеников с доступом и прогрессом по курсам.
@Service
public class StudentDealService {

    private static final ZoneId MOSCOW_ZONE =
            ZoneId.of("Europe/Moscow");

    private static final String ACTIVE = "ACTIVE";
    private static final String CLOSING_SOON = "CLOSING_SOON";
    private static final String ACCESS_CLOSED = "ACCESS_CLOSED";
    private static final String UPSELL = "UPSELL";
    private static final String GRADUATES = "GRADUATES";

    private final StudentDealRepository studentDealRepository;
    private final UserCourseAccessRepository accessRepository;
    private final LessonRepository lessonRepository;
    private final LessonProgressRepository progressRepository;

    public StudentDealService(
            StudentDealRepository studentDealRepository,
            UserCourseAccessRepository accessRepository,
            LessonRepository lessonRepository,
            LessonProgressRepository progressRepository
    ) {
        this.studentDealRepository = studentDealRepository;
        this.accessRepository = accessRepository;
        this.lessonRepository = lessonRepository;
        this.progressRepository = progressRepository;
    }

    // Создаю карточку при выдаче доступа или обновляю существующую.
    @Transactional
    public StudentDeal syncFromAccess(UserCourseAccess access) {
        if (access == null || access.getId() == null) {
            throw new IllegalArgumentException(
                    "Сначала необходимо сохранить запись доступа"
            );
        }

        StudentDeal deal = studentDealRepository
                .findByCourseAccess_Id(access.getId())
                .orElseGet(StudentDeal::new);

        deal.setCourseAccess(access);
        deal.setStudent(access.getUser());
        deal.setCourse(access.getCourse());
        deal.setAccessUntil(access.getAccessUntil());

        // При отключении доступа карточка конкретного курса уходит в «Апсейл».
        if (!access.isEnabled()) {
            deal.setStage(UPSELL);
        } else if (!GRADUATES.equals(deal.getStage())) {
            // При выдаче или продлении пересчитываю этап по сроку доступа.
            deal.setStage(calculateStage(access));
        }

        return studentDealRepository.save(deal);
    }

    // Вычисляю этап по сроку доступа.
    private String calculateStage(UserCourseAccess access) {
        if (!access.isEnabled()) {
            return UPSELL;
        }

        LocalDate today = LocalDate.now(MOSCOW_ZONE);
        LocalDate accessUntil = access.getAccessUntil();

        if (accessUntil == null || accessUntil.isBefore(today)) {
            return ACCESS_CLOSED;
        }

        long daysRemaining = ChronoUnit.DAYS.between(today, accessUntil);

        if (daysRemaining <= 5) {
            return CLOSING_SOON;
        }

        return ACTIVE;
    }

    // Проверяю, завершены ли все уроки курса, по которому обновился прогресс.
    @Transactional
    public void syncCourseCompletion(Long studentId, Long courseId) {
        if (studentId == null || courseId == null) {
            return;
        }

        List<Lesson> lessons =
                lessonRepository.findAllByCourse_IdOrderByOrderNumberAsc(courseId);

        // Не перевожу карточку в «Апсейл», если у курса пока нет уроков.
        if (lessons.isEmpty()) {
            return;
        }

        List<LessonProgress> progressList =
                progressRepository
                        .findAllByUser_IdAndLesson_Course_IdOrderByUpdatedAtDesc(
                                studentId,
                                courseId
                        );

        long completedLessons = progressList.stream()
                .filter(progress ->
                        "COMPLETED".equalsIgnoreCase(progress.getStatus()))
                .count();

        if (completedLessons < lessons.size()) {
            return;
        }

        List<StudentDeal> studentDeals =
                studentDealRepository.findAllByStudent_IdOrderByCreatedAtDesc(
                        studentId
                );

        for (StudentDeal deal : studentDeals) {
            if (deal.getCourse() == null
                    || !deal.getCourse().getId().equals(courseId)) {
                continue;
            }

            // Не меняю вручную назначенный этап «Выпускники».
            if (GRADUATES.equals(deal.getStage())) {
                continue;
            }

            // Завершение курса переводит только карточку этого курса.
            deal.setStage(UPSELL);
            studentDealRepository.save(deal);
        }
    }

    // Ежедневно обновляю сроки, сохраняя «Апсейл» и «Выпускники».
    @Transactional
    public void refreshAutomaticStages() {
        List<StudentDeal> deals = studentDealRepository.findAll();

        for (StudentDeal deal : deals) {
            UserCourseAccess access = deal.getCourseAccess();

            if (access == null) {
                continue;
            }

            deal.setStudent(access.getUser());
            deal.setCourse(access.getCourse());
            deal.setAccessUntil(access.getAccessUntil());

            // Ручное отключение доступа всегда означает «Апсейл».
            if (!access.isEnabled()) {
                deal.setStage(UPSELL);
                continue;
            }

            // Сохраняю этапы, назначенные по завершению курса или вручную.
            if (GRADUATES.equals(deal.getStage())
                    || UPSELL.equals(deal.getStage())) {
                continue;
            }

            deal.setStage(calculateStage(access));
        }

        studentDealRepository.saveAll(deals);
    }

    // Получаю карточку воронки по идентификатору.
    @Transactional(readOnly = true)
    public StudentDeal getById(Long id) {
        return studentDealRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Карточка ученика не найдена"
                ));
    }

    // Позволяю вручную менять этап карточки.
    @Transactional
    public StudentDeal changeStage(Long id, String requestedStage) {
        StudentDeal deal = getById(id);

        if (requestedStage == null || requestedStage.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Необходимо указать этап"
            );
        }

        String stage = requestedStage.trim().toUpperCase();

        if (!List.of(
                ACTIVE,
                CLOSING_SOON,
                ACCESS_CLOSED,
                UPSELL,
                GRADUATES
        ).contains(stage)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Неизвестный этап воронки учеников"
            );
        }

        if (deal.getCourseAccess() != null
                && !deal.getCourseAccess().isEnabled()
                && !UPSELL.equals(stage)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "При вручную отключённом доступе этап должен быть «Апсейл»"
            );
        }

        deal.setStage(stage);
        return studentDealRepository.save(deal);
    }

    // Возвращаю все карточки учеников для CRM.
    @Transactional(readOnly = true)
    public List<StudentDeal> findAll() {
        return studentDealRepository.findAll();
    }
}