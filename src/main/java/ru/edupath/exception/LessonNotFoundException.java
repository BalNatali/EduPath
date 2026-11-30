package ru.edupath.exception;

// Создаю исключение для ситуации, когда урок не найден
public class LessonNotFoundException extends RuntimeException {

    // Формирую сообщение с ID отсутствующего урока
    public LessonNotFoundException(Long id) {
        super("Урок с ID " + id + " не найден");
    }
}