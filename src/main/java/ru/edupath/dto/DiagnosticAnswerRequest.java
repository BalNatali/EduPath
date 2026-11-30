
package ru.edupath.dto;

import java.util.List;

// Описываю ответы ученика, которые получаю для входного контроля.
public class DiagnosticAnswerRequest {

    // Получаю идентификатор задания, на которое отвечает ученик.
    private Long assignmentId;

    // Получаю текстовый ответ, если задание требует ввода текста.
    private String answer;

    // Получаю идентификаторы выбранных вариантов теста.
    private List<Long> selectedOptionIds;

    public DiagnosticAnswerRequest() {
    }

    public Long getAssignmentId() {
        return assignmentId;
    }

    public void setAssignmentId(Long assignmentId) {
        this.assignmentId = assignmentId;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public List<Long> getSelectedOptionIds() {
        return selectedOptionIds;
    }

    public void setSelectedOptionIds(List<Long> selectedOptionIds) {
        this.selectedOptionIds = selectedOptionIds;
    }
}
