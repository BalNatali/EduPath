package ru.edupath.dto;

import java.util.Set;

// Описываю безопасные данные пользователя для личного и родительского кабинета.
public class ProfileResponse {

    private Long id;
    private String email;
    private String fullName;
    private String firstName;
    private String role;
    private Long parentId;
    private String phone;
    private String telegramUsername;
    private String timeZone;
    private Set<String> adminPermissions = Set.of();

    public ProfileResponse() {
    }

    public ProfileResponse(
            Long id,
            String email,
            String fullName,
            String firstName,
            String role,
            Long parentId,
            String phone,
            String telegramUsername,
            String timeZone
    ) {
        this.id = id;
        this.email = email;
        this.fullName = fullName;
        this.firstName = firstName;
        this.role = role;
        this.parentId = parentId;
        this.phone = phone;
        this.telegramUsername = telegramUsername;
        this.timeZone = timeZone;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getRole() {
        return role;
    }

    public Long getParentId() {
        return parentId;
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

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setTelegramUsername(String telegramUsername) {
        this.telegramUsername = telegramUsername;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public Set<String> getAdminPermissions() {
        return adminPermissions;
    }

    public void setAdminPermissions(Set<String> adminPermissions) {
        this.adminPermissions = adminPermissions == null
                ? Set.of()
                : Set.copyOf(adminPermissions);
    }
}
