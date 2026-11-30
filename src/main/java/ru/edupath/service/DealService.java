package ru.edupath.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.Course;
import ru.edupath.entity.Deal;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.CourseRepository;
import ru.edupath.repository.DealRepository;
import ru.edupath.repository.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Управляю сделками, выбранными курсами и ответственными сотрудниками.
@Service
public class DealService {

    private static final Set<String> ALLOWED_STAGES = Set.of(
            "NEW",
            "IGNORED",
            "CONTACTED",
            "WAITING_PAYMENT",
            "SUCCESS",
            "CLOSED"
    );

    private final DealRepository dealRepository;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;

    public DealService(
            DealRepository dealRepository,
            UserRepository userRepository,
            CourseRepository courseRepository
    ) {
        this.dealRepository = dealRepository;
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
    }

    // Получаю все сделки от новых к старым.
    @Transactional(readOnly = true)
    public List<Deal> getAllDeals() {
        return dealRepository.findAllByOrderByCreatedAtDesc();
    }

    // Получаю сделку по ID.
    @Transactional(readOnly = true)
    public Deal getDealById(Long id) {
        return dealRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Сделка с ID " + id + " не найдена"
                ));
    }

    // Проверяю, что выбранный ответственный — менеджер или руководитель.
    private User getResponsible(Long responsibleId) {
        if (responsibleId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Необходимо назначить ответственного"
            );
        }

        User user = userRepository.findById(responsibleId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Ответственный сотрудник не найден"
                ));

        if (user.getRole() != UserRole.MANAGER
                && user.getRole() != UserRole.LEADERSHIP) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Ответственным можно назначить только менеджера или руководителя"
            );
        }

        return user;
    }

    // Получаю только существующий курс из каталога.
    private Course getCourse(Long courseId) {
        if (courseId == null) {
            return null;
        }

        return courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Выбранный курс не найден в каталоге"
                ));
    }

    // Проверяю и нормализую этап воронки.
    private String normalizeStage(String stage) {
        String normalized = stage == null
                ? ""
                : stage.trim().toUpperCase(Locale.ROOT);

        if (!ALLOWED_STAGES.contains(normalized)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Неизвестный этап сделки: " + stage
            );
        }

        return normalized;
    }

    // Создаю сделку сразу в выбранном этапе.
    @Transactional
    public Deal createDeal(
            String clientName,
            String phone,
            String email,
            Long courseId,
            BigDecimal amount,
            String comment,
            String stage,
            Long responsibleId
    ) {
        User responsible = getResponsible(responsibleId);
        Course course = getCourse(courseId);

        Deal deal = new Deal();
        deal.setClientName(clientName.trim());
        deal.setPhone(normalize(phone));
        deal.setEmail(normalize(email));
        deal.setContact(buildLegacyContact(phone, email));
        deal.setCourseId(course == null ? null : course.getId());
        deal.setCourseName(course == null ? null : course.getTitle());
        deal.setAmount(amount);
        deal.setComment(normalize(comment));
        deal.setStage(stage == null || stage.isBlank()
                ? "NEW"
                : normalizeStage(stage));
        deal.setResponsibleId(responsible.getId());
        deal.setResponsibleEmail(responsible.getEmail());

        if (isClosedStage(deal.getStage())) {
            deal.setClosedAt(LocalDateTime.now());
        }

        return dealRepository.save(deal);
    }

    // Обновляю этап и фиксирую дату закрытия при завершении сделки.
    @Transactional
    public Deal updateStage(Long id, String stage) {
        Deal deal = getDealById(id);
        String normalizedStage = normalizeStage(stage);

        deal.setStage(normalizedStage);

        if (isClosedStage(normalizedStage)) {
            if (deal.getClosedAt() == null) {
                deal.setClosedAt(LocalDateTime.now());
            }
        } else {
            deal.setClosedAt(null);
        }

        return dealRepository.save(deal);
    }

    // Обновляю карточку сделки, сохраняя обязательного ответственного.
    @Transactional
    public Deal updateDeal(
            Long id,
            String clientName,
            String phone,
            String email,
            Long courseId,
            BigDecimal amount,
            String comment,
            String stage,
            Long responsibleId
    ) {
        Deal deal = getDealById(id);
        User responsible = getResponsible(responsibleId);
        Course course = getCourse(courseId);

        String normalizedStage = stage == null || stage.isBlank()
                ? deal.getStage()
                : normalizeStage(stage);

        deal.setClientName(clientName.trim());
        deal.setPhone(normalize(phone));
        deal.setEmail(normalize(email));
        deal.setContact(buildLegacyContact(phone, email));
        deal.setCourseId(course == null ? null : course.getId());
        deal.setCourseName(course == null ? null : course.getTitle());
        deal.setAmount(amount);
        deal.setComment(normalize(comment));
        deal.setResponsibleId(responsible.getId());
        deal.setResponsibleEmail(responsible.getEmail());
        deal.setStage(normalizedStage);

        if (isClosedStage(normalizedStage)) {
            if (deal.getClosedAt() == null) {
                deal.setClosedAt(LocalDateTime.now());
            }
        } else {
            deal.setClosedAt(null);
        }

        return dealRepository.save(deal);
    }

    // Удаляю сделку после проверки её существования.
    @Transactional
    public void deleteDeal(Long id) {
        if (!dealRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Сделка с ID " + id + " не найдена"
            );
        }

        dealRepository.deleteById(id);
    }

    private boolean isClosedStage(String stage) {
        return "SUCCESS".equals(stage) || "CLOSED".equals(stage);
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String buildLegacyContact(String phone, String email) {
        String normalizedPhone = normalize(phone);
        String normalizedEmail = normalize(email);

        if (normalizedPhone != null && normalizedEmail != null) {
            return normalizedPhone + " / " + normalizedEmail;
        }

        return normalizedPhone != null ? normalizedPhone : normalizedEmail;
    }
}