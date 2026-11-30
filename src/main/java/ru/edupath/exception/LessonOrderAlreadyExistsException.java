package ru.edupath.exception;

// Создаю исключение для повторяющегося номера урока в курсе
public class LessonOrderAlreadyExistsException extends RuntimeException {

    // Формирую сообщение с ID курса и занятым номером урока
    public LessonOrderAlreadyExistsException(Long courseId, Integer orderNumber) {
        super(
                "Урок с порядковым номером " + orderNumber
                        + " уже существует в курсе с ID " + courseId
        );
    }
}