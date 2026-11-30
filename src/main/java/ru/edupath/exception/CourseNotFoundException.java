package ru.edupath.exception;

// Сообщаю, что курс не найден
public class CourseNotFoundException extends RuntimeException {

    public CourseNotFoundException(Long id) {
        super("Курс с ID " + id + " не найден");
    }
}