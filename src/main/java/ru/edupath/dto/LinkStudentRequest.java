
package ru.edupath.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Описываю данные, которые использую для привязки аккаунта ученика.
public class LinkStudentRequest {

    @NotBlank(message = "Укажи почту ученика")
    @Email(message = "Укажи корректную почту")
    @Size(max = 100, message = "Почта слишком длинная")
    private String studentEmail;

    // Прошу пароль ученика, чтобы чужой аккаунт нельзя было привязать только по почте.
    @NotBlank(message = "Укажи пароль ученика")
    @Size(max = 100, message = "Пароль слишком длинный")
    private String studentPassword;

    public LinkStudentRequest() {
    }

    public String getStudentEmail() {
        return studentEmail;
    }

    public void setStudentEmail(String studentEmail) {
        this.studentEmail = studentEmail;
    }

    public String getStudentPassword() {
        return studentPassword;
    }

    public void setStudentPassword(String studentPassword) {
        this.studentPassword = studentPassword;
    }
}
