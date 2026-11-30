
package ru.edupath.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.edupath.entity.UserRole;

public class RegisterRequest {

    @NotBlank(message = "Укажите имя")
    @Size(max = 100, message = "Имя не должно превышать 100 символов")
    private String fullName;

    @NotBlank(message = "Укажите email")
    @Email(message = "Укажите корректный email")
    @Size(max = 100, message = "Email не должен превышать 100 символов")
    private String email;

    @NotBlank(message = "Укажите пароль")
    @Size(min = 8, max = 72,
            message = "Пароль должен содержать от 8 до 72 символов")
    private String password;

    @NotNull(message = "Выберите тип аккаунта")
    private UserRole role;

    public RegisterRequest() {
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }
}
