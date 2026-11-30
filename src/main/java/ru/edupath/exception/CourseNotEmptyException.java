package ru.edupath.exception;

// Сообщаю, что курс нельзя удалить из-за связанных учебных данных.
public class CourseNotEmptyException extends RuntimeException {

    public CourseNotEmptyException() {
        super("Нельзя удалить курс: с ним связаны доступы учеников или другие учебные данные.");
    }
}
