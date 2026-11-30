
package ru.edupath.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Создаю DTO для получения данных при создании и редактировании раздела курсов
public class CourseSectionRequest {

    // Проверяю, что название раздела заполнено и не превышает 100 символов
    @NotBlank(message = "Название раздела не может быть пустым")
    @Size(max = 100, message = "Название раздела не должно превышать 100 символов")
    private String name;

    // Проверяю, что описание раздела не превышает 500 символов
    @Size(max = 500, message = "Описание раздела не должно превышать 500 символов")
    private String description;

    // Получаю путь к изображению раздела
    @Size(max = 1000, message = "Ссылка на изображение слишком длинная")
    private String imageUrl;

    // Создаю пустой конструктор для работы с входящими данными
    public CourseSectionRequest() {
    }

    // Получаю название раздела
    public String getName() {
        return name;
    }

    // Записываю название раздела
    public void setName(String name) {
        this.name = name;
    }

    // Получаю описание раздела
    public String getDescription() {
        return description;
    }

    // Записываю описание раздела
    public void setDescription(String description) {
        this.description = description;
    }

    // Получаю путь к изображению раздела
    public String getImageUrl() {
        return imageUrl;
    }

    // Записываю путь к изображению раздела
    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }
}
