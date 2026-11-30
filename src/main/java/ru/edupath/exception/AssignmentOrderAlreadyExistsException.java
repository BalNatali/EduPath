
package ru.edupath.exception;

public class AssignmentOrderAlreadyExistsException extends RuntimeException {

    public AssignmentOrderAlreadyExistsException(
            Long lessonId,
            Integer orderNumber
    ) {
        super(
                "Задание с порядковым номером " + orderNumber
                        + " уже существует в уроке с ID " + lessonId
        );
    }
}
