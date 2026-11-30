
package ru.edupath.exception;

// Создаю исключение для ситуации, когда раздел курсов не найден
public class CourseSectionNotFoundException extends RuntimeException {

    // Формирую сообщение об ошибке с ID ненайденного раздела
    public CourseSectionNotFoundException(Long id) {
        super("Раздел курсов с ID " + id + " не найден");
    }
}
