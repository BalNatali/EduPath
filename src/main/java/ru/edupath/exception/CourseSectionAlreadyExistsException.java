
package ru.edupath.exception;

// Создаю исключение для ситуации, когда раздел с таким названием уже существует
public class CourseSectionAlreadyExistsException extends RuntimeException {

    // Формирую сообщение об ошибке с названием повторяющегося раздела
    public CourseSectionAlreadyExistsException(String name) {
        super("Раздел с названием «" + name + "» уже существует");
    }
}
