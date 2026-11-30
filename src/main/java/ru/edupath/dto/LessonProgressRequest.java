package ru.edupath.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Описываю данные, которые принимаю для обновления прогресса.
public class LessonProgressRequest {

    @NotBlank(message = "Укажи статус урока")
    @Size(max = 20, message = "Статус не должен превышать 20 символов")
    private String status;

    @Min(value = 0, message = "Баллы не могут быть отрицательными")
    @Max(value = 100, message = "Максимальный балл — 100")
    private Integer score;

    public LessonProgressRequest() {
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }
}