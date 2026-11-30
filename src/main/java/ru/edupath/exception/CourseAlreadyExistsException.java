package ru.edupath.exception;

// Сообщаю, что курс уже существует
public class CourseAlreadyExistsException extends RuntimeException {

    public CourseAlreadyExistsException(String title) {
        super("Курс с названием \"" + title + "\" уже существует");
    }
}
