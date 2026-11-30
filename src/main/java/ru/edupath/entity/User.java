package ru.edupath.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @JsonIgnore
    @Column(nullable = false)
    private String passwordHash;

    // Сохраняю полное имя для совместимости со старыми аккаунтами.
    @Column(nullable = false, length = 100)
    private String fullName;

    // По умолчанию не скрываю информацию об оплате для ученика.
    @Column(name = "hide_payment_for_student", nullable = false)
    private boolean hidePaymentForStudent = false;

    // Добавляю отдельные поля ФИО для административной карточки.
    @Column(length = 100)
    private String lastName;

    @Column(length = 100)
    private String firstName;

    @Column(length = 100)
    private String patronymic;

    @Column(length = 30)
    private String phone;

    @Column(length = 100)
    private String telegramUsername;

    // Храню часовой пояс ученика в формате IANA.
    @Column(name = "time_zone", length = 64)
    private String timeZone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    @JsonIgnore
    private User parent;

    // Храню дополнительные права сотрудника отдельно от его базовой роли.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "user_admin_permissions",
            joinColumns = @JoinColumn(name = "user_id")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "permission", nullable = false, length = 40)
    private Set<AdminPermission> adminPermissions =
            new LinkedHashSet<>();

    public User() {
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public boolean isHidePaymentForStudent() {
        return hidePaymentForStudent;
    }

    public String getLastName() {
        return lastName;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getPatronymic() {
        return patronymic;
    }

    public String getPhone() {
        return phone;
    }

    public String getTelegramUsername() {
        return telegramUsername;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public UserRole getRole() {
        return role;
    }

    public User getParent() {
        return parent;
    }

    public Set<AdminPermission> getAdminPermissions() {
        return new LinkedHashSet<>(adminPermissions);
    }

    public void setAdminPermissions(
            Set<AdminPermission> adminPermissions
    ) {
        this.adminPermissions = adminPermissions == null
                ? new LinkedHashSet<>()
                : new LinkedHashSet<>(adminPermissions);
    }

    public boolean hasPermission(AdminPermission permission) {
        return role == UserRole.ADMIN
                || adminPermissions.contains(permission);
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public void setHidePaymentForStudent(boolean hidePaymentForStudent) {
        this.hidePaymentForStudent = hidePaymentForStudent;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public void setPatronymic(String patronymic) {
        this.patronymic = patronymic;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setTelegramUsername(String telegramUsername) {
        this.telegramUsername = telegramUsername;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public void setParent(User parent) {
        this.parent = parent;
    }

}