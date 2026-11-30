
package ru.edupath.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Описываю данные, которые получаю при создании и редактировании задания.
public class AssignmentRequest {

    @NotBlank(message = "Название задания не должно быть пустым")
    @Size(max = 150, message = "Название задания не должно превышать 150 символов")
    private String title;

    @Size(max = 2000, message = "Описание задания не должно превышать 2000 символов")
    private String description;

    // Принимаю несколько правильных текстовых ответов через разделитель |.
    @Size(max = 4000, message = "Ответ не должен превышать 4000 символов")
    private String correctAnswer;

    // Принимаю тип задания, поддерживаемый сервисом.
    private String assignmentType = "TEXT";

    // Принимаю варианты ответа теста в формате JSON.
    @Size(max = 20000, message = "Варианты ответов не должны превышать 20000 символов")
    private String optionsJson;

    // Принимаю пары для сопоставления в формате JSON.
    @Size(max = 20000, message = "Пары для сопоставления не должны превышать 20000 символов")
    private String pairsJson;

    // Указываю, требуется ли ручная проверка преподавателем.
    private Boolean manualReviewRequired = false;

    // Принимаю комментарий преподавателя.
    @Size(max = 2000, message = "Комментарий не должен превышать 2000 символов")
    private String teacherFeedback;

    @NotNull(message = "Укажи порядковый номер задания")
    @Min(value = 1, message = "Порядковый номер задания должен быть не меньше 1")
    private Integer orderNumber;

    // Создаю пустой объект для получения данных из запроса.
    public AssignmentRequest() {
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCorrectAnswer() {
        return correctAnswer;
    }

    public void setCorrectAnswer(String correctAnswer) {
        this.correctAnswer = correctAnswer;
    }

    public String getAssignmentType() {
        return assignmentType;
    }

    public void setAssignmentType(String assignmentType) {
        this.assignmentType = assignmentType;
    }

    public String getOptionsJson() {
        return optionsJson;
    }

    public void setOptionsJson(String optionsJson) {
        this.optionsJson = optionsJson;
    }

    public String getPairsJson() {
        return pairsJson;
    }

    public void setPairsJson(String pairsJson) {
        this.pairsJson = pairsJson;
    }

    public Boolean getManualReviewRequired() {
        return manualReviewRequired;
    }

    public void setManualReviewRequired(Boolean manualReviewRequired) {
        this.manualReviewRequired = manualReviewRequired;
    }

    public String getTeacherFeedback() {
        return teacherFeedback;
    }

    public void setTeacherFeedback(String teacherFeedback) {
        this.teacherFeedback = teacherFeedback;
    }

    public Integer getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(Integer orderNumber) {
        this.orderNumber = orderNumber;
    }
}
