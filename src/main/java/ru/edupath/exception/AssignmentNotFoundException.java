
package ru.edupath.exception;

public class AssignmentNotFoundException extends RuntimeException {

    public AssignmentNotFoundException(Long assignmentId) {
        super("Задание с ID " + assignmentId + " не найдено");
    }
}
