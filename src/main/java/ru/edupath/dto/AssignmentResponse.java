
package ru.edupath.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Определяю данные задания, которые возвращаю клиенту.
public class AssignmentResponse {

    private Long id;
    private Long lessonId;
    private String title;
    private String description;
    private String imageUrl;
    private String correctFeedbackImageUrl;
    private String incorrectFeedbackImageUrl;
    private Integer orderNumber;

    // Передаю тип задания ученику и админке.
    private String assignmentType;

    // Сохраняю совместимость со старым одиночным файлом.
    private String fileUrl;
    private String fileName;
    private String downloadUrl;

    // Передаю все дополнительные файлы задания.
    private List<AssignmentFileResponse> files = new ArrayList<>();

    // Передаю варианты ответов для теста.
    private String optionsJson;

    // Передаю только левые элементы сопоставления ученику.
    private String pairsJson;

    // Передаю перемешанный набор правых вариантов без правильных связей.
    private String rightOptionsJson;

    // Передаю, нужна ли ручная проверка преподавателем.
    private Boolean manualReviewRequired;

    // Передаю комментарий преподавателя.
    private String teacherFeedback;

    public AssignmentResponse() {
    }

    // Формирую базовый ответ из сохранённого задания.
    public AssignmentResponse(
            Long id,
            String title,
            String description,
            String imageUrl,
            Integer orderNumber
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.imageUrl = imageUrl;
        this.orderNumber = orderNumber;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getLessonId() {
        return lessonId;
    }

    public void setLessonId(Long lessonId) {
        this.lessonId = lessonId;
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

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getCorrectFeedbackImageUrl() {
        return correctFeedbackImageUrl;
    }

    public void setCorrectFeedbackImageUrl(String imageUrl) {
        this.correctFeedbackImageUrl = imageUrl;
    }

    public String getIncorrectFeedbackImageUrl() {
        return incorrectFeedbackImageUrl;
    }

    public void setIncorrectFeedbackImageUrl(String imageUrl) {
        this.incorrectFeedbackImageUrl = imageUrl;
    }

    public Integer getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(Integer orderNumber) {
        this.orderNumber = orderNumber;
    }

    public String getAssignmentType() {
        return assignmentType;
    }

    public void setAssignmentType(String assignmentType) {
        this.assignmentType = assignmentType;
    }

    public String getFileUrl() {
        return fileUrl;
    }

    public void setFileUrl(String fileUrl) {
        this.fileUrl = fileUrl;
    }

    public String getDownloadUrl() {
        return downloadUrl;
    }

    public void setDownloadUrl(String downloadUrl) {
        this.downloadUrl = downloadUrl;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public List<AssignmentFileResponse> getFiles() {
        return files;
    }

    public void setFiles(List<AssignmentFileResponse> files) {
        this.files = files == null ? new ArrayList<>() : files;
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

    public String getRightOptionsJson() {
        return rightOptionsJson;
    }

    public void setRightOptionsJson(String rightOptionsJson) {
        this.rightOptionsJson = rightOptionsJson;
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

    // Описываю отдельный файл, прикреплённый к заданию.
    public static class AssignmentFileResponse {

        private Long id;
        private String fileName;
        private String fileUrl;
        private String downloadUrl;
        private LocalDateTime createdAt;

        public AssignmentFileResponse() {
        }

        public AssignmentFileResponse(
                Long id,
                String fileName,
                String fileUrl,
                LocalDateTime createdAt
        ) {
            this.id = id;
            this.fileName = fileName;
            this.fileUrl = fileUrl;
            this.createdAt = createdAt;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getFileName() {
            return fileName;
        }

        public void setFileName(String fileName) {
            this.fileName = fileName;
        }

        public String getFileUrl() {
            return fileUrl;
        }

        public void setFileUrl(String fileUrl) {
            this.fileUrl = fileUrl;
        }

        public String getDownloadUrl() {
            return downloadUrl;
        }

        public void setDownloadUrl(String downloadUrl) {
            this.downloadUrl = downloadUrl;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
        }
    }
}
