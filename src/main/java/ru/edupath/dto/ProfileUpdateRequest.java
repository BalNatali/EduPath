package ru.edupath.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Принимаю редактируемые пользователем данные профиля.
public class ProfileUpdateRequest {

    @NotBlank(message = "Укажи имя")
    @Size(max = 100, message = "Имя не должно превышать 100 символов")
    private String fullName;

    @Size(max = 30, message = "Телефон не должен превышать 30 символов")
    private String phone;

    @Size(
            max = 100,
            message = "Имя пользователя Telegram не должно превышать 100 символов"
    )
    private String telegramUsername;

    @Size(max = 64, message = "Некорректный часовой пояс")
    private String timeZone;

    public ProfileUpdateRequest() {
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getTelegramUsername() {
        return telegramUsername;
    }

    public void setTelegramUsername(String telegramUsername) {
        this.telegramUsername = telegramUsername;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }
}