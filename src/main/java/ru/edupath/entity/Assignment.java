
package ru.edupath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "assignment",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_assignment_lesson_order",
                        columnNames = {"lesson_id", "order_number"}
                )
        }
)
public class Assignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    // Храню все допустимые текстовые ответы через разделитель |.
    @Column(name = "correct_answer", nullable = false, length = 4000)
    private String correctAnswer = "";

    // Храню тип задания.
    @Column(name = "assignment_type", nullable = false, length = 20)
    private String assignmentType = "TEXT";

    // Храню основное изображение задания.
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    // Храню изображение для правильного ответа.
    @Column(name = "correct_feedback_image_url", length = 500)
    private String correctFeedbackImageUrl;

    // Храню изображение для неправильного ответа.
    @Column(name = "incorrect_feedback_image_url", length = 500)
    private String incorrectFeedbackImageUrl;

    // Храню ссылку на дополнительный файл задания.
    @Column(name = "file_url", length = 500)
    private String fileUrl;

    // Храню исходное имя дополнительного файла.
    @Column(name = "file_name", length = 255)
    private String fileName;

    // Храню варианты ответов теста в JSON.
    @Column(name = "options_json", columnDefinition = "TEXT")
    private String optionsJson;

    // Храню пары для задания на сопоставление в JSON.
    @Column(name = "pairs_json", columnDefinition = "TEXT")
    private String pairsJson;

    // Указываю, нужна ли ручная проверка преподавателем.
    @Column(name = "manual_review_required", nullable = false)
    private Boolean manualReviewRequired = false;

    // Храню комментарий преподавателя.
    @Column(name = "teacher_feedback", length = 2000)
    private String teacherFeedback;

    @Column(name = "order_number", nullable = false)
    private Integer orderNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id", nullable = false)
    private Lesson lesson;

    // Создаю пустой объект для загрузки задания из базы данных.
    protected Assignment() {
    }

    // Создаю обычное текстовое задание.
    public Assignment(
            String title,
            String description,
            String correctAnswer,
            Integer orderNumber,
            Lesson lesson
    ) {
        this.title = title;
        this.description = description;
        this.correctAnswer = correctAnswer == null ? "" : correctAnswer;
        this.assignmentType = "TEXT";
        this.orderNumber = orderNumber;
        this.lesson = lesson;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getCorrectAnswer() {
        return correctAnswer;
    }

    // Возвращаю все допустимые варианты текстового ответа.
    public java.util.List<String> getCorrectAnswers() {
        if (correctAnswer == null || correctAnswer.isBlank()) {
            return java.util.List.of();
        }

        return java.util.Arrays.stream(correctAnswer.split("\\|"))
                .map(String::trim)
                .filter(answer -> !answer.isEmpty())
                .toList();
    }

    public String getAssignmentType() {
        return assignmentType;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getCorrectFeedbackImageUrl() {
        return correctFeedbackImageUrl;
    }

    public String getIncorrectFeedbackImageUrl() {
        return incorrectFeedbackImageUrl;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public String getFileName() {
        return fileName;
    }

    public String getOptionsJson() {
        return optionsJson;
    }

    public String getPairsJson() {
        return pairsJson;
    }

    public Boolean getManualReviewRequired() {
        return manualReviewRequired;
    }

    public String getTeacherFeedback() {
        return teacherFeedback;
    }

    public Integer getOrderNumber() {
        return orderNumber;
    }

    public Lesson getLesson() {
        return lesson;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setCorrectAnswer(String correctAnswer) {
        this.correctAnswer = correctAnswer == null ? "" : correctAnswer;
    }

    public void setAssignmentType(String assignmentType) {
        this.assignmentType = assignmentType == null || assignmentType.isBlank()
                ? "TEXT"
                : assignmentType.trim().toUpperCase(java.util.Locale.ROOT);
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public void setCorrectFeedbackImageUrl(String imageUrl) {
        this.correctFeedbackImageUrl = imageUrl;
    }

    public void setIncorrectFeedbackImageUrl(String imageUrl) {
        this.incorrectFeedbackImageUrl = imageUrl;
    }

    public void setFileUrl(String fileUrl) {
        this.fileUrl = fileUrl;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public void setOptionsJson(String optionsJson) {
        this.optionsJson = optionsJson;
    }

    public void setPairsJson(String pairsJson) {
        this.pairsJson = pairsJson;
    }

    public void setManualReviewRequired(Boolean manualReviewRequired) {
        this.manualReviewRequired =
                manualReviewRequired != null && manualReviewRequired;
    }

    public void setTeacherFeedback(String teacherFeedback) {
        this.teacherFeedback = teacherFeedback;
    }

    public void setOrderNumber(Integer orderNumber) {
        this.orderNumber = orderNumber;
    }

    public void setLesson(Lesson lesson) {
        this.lesson = lesson;
    }
}
