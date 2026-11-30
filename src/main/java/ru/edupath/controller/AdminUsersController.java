package ru.edupath.controller;

import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.AssignmentAttempt;
import ru.edupath.entity.LessonProgress;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.AssignmentAttemptRepository;
import ru.edupath.repository.LessonProgressRepository;
import ru.edupath.repository.UserRepository;
import ru.edupath.repository.UserCourseAccessRepository;
import ru.edupath.service.AdminPermissionService;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Управляю пользователями, их ролями, семейными связями и доступами к курсам.
@RestController
@RequestMapping("/api/admin/users")
public class AdminUsersController {

    private final UserRepository userRepository;
    private final AssignmentAttemptRepository assignmentAttemptRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminPermissionService permissionService;
    private final UserCourseAccessRepository courseAccessRepository;

    // Подключаю репозитории, кодировщик паролей и сервис разрешений.
    public AdminUsersController(
            UserRepository userRepository,
            AssignmentAttemptRepository assignmentAttemptRepository,
            LessonProgressRepository lessonProgressRepository,
            PasswordEncoder passwordEncoder,
            AdminPermissionService permissionService,
            UserCourseAccessRepository courseAccessRepository
    ) {
        this.userRepository = userRepository;
        this.assignmentAttemptRepository = assignmentAttemptRepository;
        this.lessonProgressRepository = lessonProgressRepository;
        this.passwordEncoder = passwordEncoder;
        this.permissionService = permissionService;
        this.courseAccessRepository = courseAccessRepository;
    }

    // Получаю только те учётные записи, которыми текущему сотруднику разрешено управлять.
    @GetMapping
    public List<UserResponse> getUsers(Authentication authentication) {
        User actor = findActor(authentication);
        List<User> allUsers = userRepository.findAll();
        List<User> visibleUsers = allUsers.stream()
                .filter(user -> canViewUser(actor, user.getRole()))
                .toList();
        return visibleUsers.stream()
                .map(user -> toResponse(user, visibleUsers))
                .toList();
    }

    // Получаю карточку пользователя только в пределах выданных полномочий.
    @GetMapping("/{id}")
    public UserResponse getUser(@PathVariable Long id, Authentication authentication) {
        User actor = findActor(authentication);
        User user = findUser(id);
        checkCanViewUser(actor, user.getRole());
        List<User> visibleUsers = userRepository.findAll().stream()
                .filter(item -> canViewUser(actor, item.getRole()))
                .toList();
        return toResponse(user, visibleUsers);
    }

    // Создаю пользователя с проверкой полномочий сотрудника.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(
            @Valid @RequestBody UserRequest request,
            Authentication authentication
    ) {
        User actor = findActor(authentication);
        UserRole role = validateRole(request.role());

        checkCanManageRole(actor, role);

        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Пользователь с таким email уже существует"
            );
        }

        User user = new User();

        applyName(
                user,
                request.fullName(),
                request.lastName(),
                request.firstName(),
                request.patronymic()
        );

        user.setEmail(email);
        user.setPasswordHash(
                passwordEncoder.encode(request.password())
        );
        user.setRole(role);
        user.setPhone(normalizeOptional(request.phone()));
        user.setTelegramUsername(
                normalizeTelegram(request.telegramUsername())
        );

        applyRequestedPermissions(
                actor,
                user,
                request.adminPermissions()
        );

        if (request.parentId() != null) {
            if (role != UserRole.STUDENT
                    && role != UserRole.ADULT_STUDENT) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Привязка к родителю доступна только для ученика"
                );
            }

            user.setParent(findParent(request.parentId()));
        }

        User saved = userRepository.save(user);
        syncChildren(actor, saved, request.childIds());
        return toResponse(saved, userRepository.findAll());
    }

    // Обновляю данные пользователя, не позволяя менять чужие полномочия.
    @PutMapping("/{id}")
    public UserResponse updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UserUpdateRequest request,
            Authentication authentication
    ) {
        User actor = findActor(authentication);
        User user = findUser(id);

        checkCanManageRole(actor, user.getRole());

        String email = normalizeEmail(request.email());

        userRepository.findByEmailIgnoreCase(email)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Этот email уже занят другим пользователем"
                    );
                });

        UserRole oldRole = user.getRole();
        UserRole newRole = validateRole(request.role());

        checkCanManageRole(actor, newRole);

        boolean hasChildren = !userRepository
                .findAllByParent_IdOrderByFullNameAsc(id)
                .isEmpty();

        if (oldRole == UserRole.PARENT
                && newRole != UserRole.PARENT
                && hasChildren) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Сначала отвяжите учеников от этого родителя"
            );
        }

        applyName(
                user,
                request.fullName(),
                request.lastName(),
                request.firstName(),
                request.patronymic()
        );

        user.setEmail(email);
        user.setRole(newRole);
        user.setPhone(normalizeOptional(request.phone()));
        user.setTelegramUsername(
                normalizeTelegram(request.telegramUsername())
        );

        // Не стираю права, если клиент не передал их в запросе.
        if (request.adminPermissions() != null) {
            applyRequestedPermissions(
                    actor,
                    user,
                    request.adminPermissions()
            );
        }

        if (request.parentId() != null) {
            if (newRole != UserRole.STUDENT
                    && newRole != UserRole.ADULT_STUDENT) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Привязка к родителю доступна только для ученика"
                );
            }

            if (request.parentId().equals(id)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Пользователь не может быть родителем самому себе"
                );
            }

            user.setParent(findParent(request.parentId()));
        } else {
            user.setParent(null);
        }

        User saved = userRepository.save(user);
        syncChildren(actor, saved, request.childIds());
        return toResponse(saved, userRepository.findAll());
    }

    // Меняю пароль только в пределах полномочий текущего сотрудника.
    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updatePassword(
            @PathVariable Long id,
            @Valid @RequestBody PasswordRequest request,
            Authentication authentication
    ) {
        User actor = findActor(authentication);
        User user = findUser(id);

        checkCanManageRole(actor, user.getRole());

        user.setPasswordHash(
                passwordEncoder.encode(request.password())
        );

        userRepository.save(user);
    }

    // Показываю, какие аккаунты затронет выбранный режим удаления.
    @GetMapping("/{id}/deletion-preview")
    public DeletionPreview previewDeletion(
            @PathVariable Long id,
            Authentication authentication
    ) {
        User actor = findActor(authentication);
        User selected = findUser(id);

        checkCanManageRole(actor, selected.getRole());

        List<User> family = getFamilyMembers(selected);

        for (User member : family) {
            checkCanManageRole(actor, member.getRole());
        }

        return new DeletionPreview(
                toSummary(selected),
                family.stream()
                        .map(this::toSummary)
                        .toList()
        );
    }

    // Удаляю выбранные аккаунты транзакционно, сохраняя целостность связей.
    @Transactional
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(
            @PathVariable Long id,
            @RequestParam(defaultValue = "single") String mode,
            Authentication authentication
    ) {
        User actor = findActor(authentication);
        User selected = findUser(id);

        checkCanManageRole(actor, selected.getRole());

        if (!mode.equals("single") && !mode.equals("family")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Неизвестный режим удаления"
            );
        }

        List<User> usersToDelete = mode.equals("family")
                ? getFamilyMembers(selected)
                : new ArrayList<>(List.of(selected));

        for (User user : usersToDelete) {
            checkCanManageRole(actor, user.getRole());
        }

        long adminsInSystem = userRepository.findAll()
                .stream()
                .filter(user -> user.getRole() == UserRole.ADMIN)
                .count();

        long adminsToDelete = usersToDelete.stream()
                .filter(user -> user.getRole() == UserRole.ADMIN)
                .count();

        if (adminsInSystem - adminsToDelete < 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Нельзя удалить последнего администратора"
            );
        }

        Set<Long> idsToDelete = usersToDelete.stream()
                .map(User::getId)
                .collect(Collectors.toSet());

        // Отвязываю оставшихся детей, если удаляется только родитель.
        for (User user : userRepository.findAll()) {
            if (user.getParent() != null
                    && idsToDelete.contains(user.getParent().getId())
                    && !idsToDelete.contains(user.getId())) {
                user.setParent(null);
                userRepository.save(user);
            }
        }

        // Удаляю историю попыток только удаляемых пользователей.
        List<AssignmentAttempt> attempts =
                assignmentAttemptRepository.findAll()
                        .stream()
                        .filter(attempt ->
                                idsToDelete.contains(
                                        attempt.getUser().getId()
                                ))
                        .toList();

        assignmentAttemptRepository.deleteAll(attempts);

        // Удаляю прогресс удаляемых пользователей, сохраняя уроки.
        List<LessonProgress> progress =
                lessonProgressRepository.findAll()
                        .stream()
                        .filter(item ->
                                idsToDelete.contains(
                                        item.getUser().getId()
                                ))
                        .toList();

        lessonProgressRepository.deleteAll(progress);

        // Сначала удаляю учеников, затем родителей.
        List<User> orderedForDeletion =
                new ArrayList<>(usersToDelete);

        orderedForDeletion.sort(Comparator.comparing(
                user -> user.getParent() == null ? 1 : 0
        ));

        userRepository.deleteAll(orderedForDeletion);
    }

    // Проверяю, входит ли роль пользователя в область полномочий сотрудника.
    // Разрешаю просмотр ученика сотрудникам с правами на учебные процессы.
    private boolean canViewUser(User actor, UserRole targetRole) {
        if (actor.getRole() == UserRole.ADMIN) return true;
        if (targetRole == UserRole.ADMIN) return false;
        if (targetRole == UserRole.TEACHER
                || targetRole == UserRole.MANAGER
                || targetRole == UserRole.LEADERSHIP) {
            return permissionService.effectivePermissions(actor)
                    .contains(AdminPermission.MANAGE_STAFF);
        }

        Set<AdminPermission> permissions =
                permissionService.effectivePermissions(actor);

        return permissions.contains(AdminPermission.MANAGE_USERS)
                || permissions.contains(AdminPermission.MANAGE_COURSE_ACCESS)
                || permissions.contains(AdminPermission.MANAGE_SCHEDULES)
                || permissions.contains(AdminPermission.MANAGE_ASSIGNMENTS);
    }

    // Проверяю право просмотра карточки, не разрешая редактирование аккаунта.
    private void checkCanViewUser(User actor, UserRole targetRole) {
        if (!canViewUser(actor, targetRole)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Недостаточно прав для просмотра этого пользователя"
            );
        }
    }

    private boolean canManageRole(User actor, UserRole targetRole) {
        if (actor.getRole() == UserRole.ADMIN) return true;
        if (targetRole == UserRole.ADMIN) return false;
        Set<AdminPermission> permissions = permissionService.effectivePermissions(actor);
        if (targetRole == UserRole.TEACHER || targetRole == UserRole.MANAGER
                || targetRole == UserRole.LEADERSHIP) {
            return permissions.contains(AdminPermission.MANAGE_STAFF);
        }
        return permissions.contains(AdminPermission.MANAGE_USERS);
    }

    // Проверяю отдельные разрешения на управление пользователями и сотрудниками.
    private void checkCanManageRole(User actor, UserRole targetRole) {
        if (actor.getRole() == UserRole.ADMIN) return;
        boolean staff = targetRole == UserRole.TEACHER
                || targetRole == UserRole.MANAGER
                || targetRole == UserRole.LEADERSHIP;
        AdminPermission required = staff
                ? AdminPermission.MANAGE_STAFF
                : AdminPermission.MANAGE_USERS;
        if (targetRole == UserRole.ADMIN || !permissionService.effectivePermissions(actor).contains(required)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Недостаточно прав для управления этой учётной записью");
        }
    }

    // Нахожу сотрудника по имени из проверенной JWT-аутентификации.
    private User findActor(Authentication authentication) {
        if (authentication == null
                || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Требуется авторизация"
            );
        }

        return userRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Учётная запись не найдена"
                ));
    }

    // Разрешаю изменять административные права только главному администратору.
    private void applyRequestedPermissions(User actor, User target, Set<AdminPermission> requested) {
        if (actor.getRole() != UserRole.ADMIN) {
            if (requested != null && !requested.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Назначать разрешения может только администратор");
            }
            return;
        }
        permissionService.applyPermissions(target, requested);
    }

    // Получаю всех участников семейной связи по родителю или ребёнку.
    private List<User> getFamilyMembers(User selected) {
        User parent = selected.getRole() == UserRole.PARENT
                ? selected
                : selected.getParent();

        if (parent == null) {
            return new ArrayList<>(List.of(selected));
        }

        List<User> family = new ArrayList<>();
        family.add(parent);
        family.addAll(
                userRepository.findAllByParent_IdOrderByFullNameAsc(
                        parent.getId()
                )
        );

        return family.stream()
                .collect(Collectors.toMap(
                        User::getId,
                        user -> user,
                        (first, second) -> first,
                        LinkedHashMap::new
                ))
                .values()
                .stream()
                .toList();
    }

    // Привязываю к родителю неограниченное число детей и отвязываю убранных из списка.
    private void syncChildren(User actor, User parent, List<Long> childIds) {
        if (parent.getRole() != UserRole.PARENT || childIds == null) {
            return;
        }

        Set<Long> wanted = new LinkedHashSet<>(childIds);

        for (User existing : userRepository.findAllByParent_IdOrderByFullNameAsc(parent.getId())) {
            if (!wanted.remove(existing.getId())) {
                existing.setParent(null);
                userRepository.save(existing);
            }
        }

        for (Long childId : wanted) {
            User child = findUser(childId);

            if (!child.getRole().isLearner()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Ребёнком можно назначить только ученика"
                );
            }

            checkCanManageRole(actor, child.getRole());
            child.setParent(parent);
            userRepository.save(child);
        }
    }

    // Нахожу пользователя по идентификатору.
    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Пользователь не найден"
                ));
    }

    // Ищу родителя и проверяю его роль.
    private User findParent(Long parentId) {
        User parent = findUser(parentId);

        if (parent.getRole() != UserRole.PARENT) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Выбранный пользователь не имеет роль «Родитель»"
            );
        }

        return parent;
    }

    // Формирую безопасное представление пользователя с его детьми и правами.
    private UserResponse toResponse(User user, List<User> allUsers) {
        List<UserSummary> children = allUsers.stream()
                .filter(item -> item.getParent() != null
                        && item.getParent().getId().equals(user.getId()))
                .map(this::toSummary)
                .toList();

        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getLastName(),
                user.getFirstName(),
                user.getPatronymic(),
                user.getEmail(),
                user.getPhone(),
                user.getTelegramUsername(),
                user.getRole(),
                user.getParent() == null
                        ? null
                        : user.getParent().getId(),
                children,
                permissionService.effectivePermissions(user),
                courseAccessRepository.findAllByUser_IdOrderByUpdatedAtDesc(user.getId())
                        .stream()
                        .map(access -> new CourseAccessSummary(
                                access.getCourse().getId(),
                                access.getCourse().getTitle(),
                                access.getAccessUntil(),
                                access.isEnabled(),
                                access.isEnabled() && access.getAccessUntil() != null
                                        && !access.getAccessUntil().isBefore(
                                        LocalDate.now(ZoneId.of("Europe/Moscow"))
                                )
                        ))
                        .toList()
        );
    }

    // Формирую краткую карточку пользователя.
    private UserSummary toSummary(User user) {
        return new UserSummary(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole()
        );
    }

    // Сохраняю части ФИО и одновременно поддерживаю полное имя.
    private void applyName(
            User user,
            String fullName,
            String lastName,
            String firstName,
            String patronymic
    ) {
        String normalizedLastName = normalizeOptional(lastName);
        String normalizedFirstName = normalizeOptional(firstName);
        String normalizedPatronymic = normalizeOptional(patronymic);

        boolean hasSeparateName = normalizedLastName != null
                || normalizedFirstName != null
                || normalizedPatronymic != null;

        if (hasSeparateName) {
            if (normalizedLastName == null
                    || normalizedFirstName == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Укажите фамилию и имя пользователя"
                );
            }

            user.setLastName(normalizedLastName);
            user.setFirstName(normalizedFirstName);
            user.setPatronymic(normalizedPatronymic);

            user.setFullName(Stream.of(
                            normalizedLastName,
                            normalizedFirstName,
                            normalizedPatronymic
                    )
                    .filter(value ->
                            value != null && !value.isBlank())
                    .collect(Collectors.joining(" ")));

            return;
        }

        String legacyFullName = normalizeOptional(fullName);

        if (legacyFullName == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Укажите фамилию и имя или полное имя пользователя"
            );
        }

        user.setFullName(legacyFullName);
    }

    // Проверяю выбранную роль.
    private UserRole validateRole(UserRole role) {
        if (role == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Выберите роль пользователя"
            );
        }

        return role;
    }

    // Нормализую email перед сохранением.
    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Укажите email"
            );
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }

    // Убираю лишние пробелы и обрабатываю пустые необязательные поля.
    private String normalizeOptional(String value) {
        return value == null || value.isBlank()
                ? null
                : value.trim();
    }

    // Нормализую имя пользователя Telegram.
    private String normalizeTelegram(String value) {
        String username = normalizeOptional(value);

        if (username == null) {
            return null;
        }

        if (username.startsWith("@")) {
            username = username.substring(1);
        }

        return username.isBlank() ? null : username;
    }

    public record UserSummary(
            Long id,
            String fullName,
            String email,
            UserRole role
    ) {}

    public record DeletionPreview(
            UserSummary selectedUser,
            List<UserSummary> affectedUsers
    ) {}

    public record CourseAccessSummary(
            Long courseId,
            String courseTitle,
            LocalDate accessUntil,
            boolean enabled,
            boolean available
    ) {}

    public record UserResponse(
            Long id,
            String fullName,
            String lastName,
            String firstName,
            String patronymic,
            String email,
            String phone,
            String telegramUsername,
            UserRole role,
            Long parentId,
            List<UserSummary> children,
            Set<AdminPermission> adminPermissions,
            List<CourseAccessSummary> courseAccesses
    ) {}

    public record UserRequest(
            @Size(max = 100, message = "Полное имя слишком длинное")
            String fullName,
            @Size(max = 100, message = "Фамилия слишком длинная")
            String lastName,
            @Size(max = 100, message = "Имя слишком длинное")
            String firstName,
            @Size(max = 100, message = "Отчество слишком длинное")
            String patronymic,
            @NotBlank(message = "Укажите email")
            @Email(message = "Укажите корректный email")
            @Size(max = 100, message = "Email слишком длинный")
            String email,
            @NotBlank(message = "Укажите пароль")
            @Size(min = 8, max = 100,
                    message = "Пароль должен содержать от 8 до 100 символов")
            String password,
            UserRole role,
            @Size(max = 30, message = "Телефон слишком длинный")
            String phone,
            @Size(max = 100, message = "Имя Telegram слишком длинное")
            String telegramUsername,
            Long parentId,
            Set<AdminPermission> adminPermissions,
            List<Long> childIds
    ) {}

    public record UserUpdateRequest(
            @Size(max = 100, message = "Полное имя слишком длинное")
            String fullName,
            @Size(max = 100, message = "Фамилия слишком длинная")
            String lastName,
            @Size(max = 100, message = "Имя слишком длинное")
            String firstName,
            @Size(max = 100, message = "Отчество слишком длинное")
            String patronymic,
            @NotBlank(message = "Укажите email")
            @Email(message = "Укажите корректный email")
            @Size(max = 100, message = "Email слишком длинный")
            String email,
            UserRole role,
            @Size(max = 30, message = "Телефон слишком длинный")
            String phone,
            @Size(max = 100, message = "Имя Telegram слишком длинное")
            String telegramUsername,
            Long parentId,
            Set<AdminPermission> adminPermissions,
            List<Long> childIds
    ) {}

    public record PasswordRequest(
            @NotBlank(message = "Укажите новый пароль")
            @Size(min = 8, max = 100,
                    message = "Пароль должен содержать от 8 до 100 символов")
            String password
    ) {}
}