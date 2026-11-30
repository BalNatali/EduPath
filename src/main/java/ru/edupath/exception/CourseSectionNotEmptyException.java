
package ru.edupath.exception;

// Создаю исключение для запрета удаления раздела, в котором есть курсы
public class CourseSectionNotEmptyException extends RuntimeException {

    // Формирую понятное сообщение о причине запрета удаления
    public CourseSectionNotEmptyException() {
        super("Нельзя удалить раздел, пока к нему привязаны курсы");
    }
}
