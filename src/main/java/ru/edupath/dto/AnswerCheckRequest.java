
package ru.edupath.dto;

import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.Size;

// Описываю данные, которые получаю от ученика для проверки задания.
public class AnswerCheckRequest {

    // Получаю обычный текстовый ответ ученика.
    @Size(max = 100000, message = "Ответ не должен превышать 100000 символов")
    private String answer;

    // Получаю идентификаторы выбранных вариантов теста.
    @Size(max = 100, message = "Можно выбрать не более 100 вариантов")
    private List<Long> selectedOptionIds;

    // Получаю пары ответов для задания на сопоставление.
    private Map<String, String> matchingPairs;

    // Получаю ссылку на изображение с рукописным ответом.
    @Size(max = 2000, message = "Ссылка на рукописный ответ слишком длинная")
    private String handwritingImageUrl;

    // Создаю пустой объект для получения данных из запроса.
    public AnswerCheckRequest() {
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

    public Map<String, String> getMatchingPairs() {
        return matchingPairs;
    }

    public void setMatchingPairs(Map<String, String> matchingPairs) {
        this.matchingPairs = matchingPairs;
    }

    public String getHandwritingImageUrl() {
        return handwritingImageUrl;
    }

    public void setHandwritingImageUrl(String handwritingImageUrl) {
        this.handwritingImageUrl = handwritingImageUrl;
    }
}
