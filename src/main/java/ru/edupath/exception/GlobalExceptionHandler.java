package ru.edupath.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import ru.edupath.dto.ErrorResponse;
import ru.edupath.exception.CourseNotEmptyException;

// Обрабатываю ошибки, которые возникают во всех контроллерах.
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Объясняю пользователю, если загружаемый файл превышает допустимый размер.
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public ErrorResponse handleMaxUploadSizeExceeded(
            MaxUploadSizeExceededException exception
    ) {
        return new ErrorResponse(
                HttpStatus.PAYLOAD_TOO_LARGE.value(),
                "Файл слишком большой. Максимальный размер — 50 МБ. Уменьшите файл или отправьте проект ZIP-архивом."
        );
    }

    // Обрабатываю ситуацию, когда курс не найден.
    @ExceptionHandler(CourseNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleCourseNotFound(CourseNotFoundException exception) {
        return new ErrorResponse(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage()
        );
    }


    // Обрабатываю попытку удалить курс, к которому привязаны учебные данные.
    @ExceptionHandler(CourseNotEmptyException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleCourseNotEmpty(CourseNotEmptyException exception) {
        return new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                exception.getMessage()
        );
    }

    // Обрабатываю ситуацию, когда раздел курсов не найден.
    @ExceptionHandler(CourseSectionNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleCourseSectionNotFound(
            CourseSectionNotFoundException exception
    ) {
        return new ErrorResponse(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage()
        );
    }

    // Обрабатываю ситуацию, когда урок не найден.
    @ExceptionHandler(LessonNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleLessonNotFound(
            LessonNotFoundException exception
    ) {
        return new ErrorResponse(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage()
        );
    }

    // Обрабатываю ситуацию, когда задание не найдено.
    @ExceptionHandler(AssignmentNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleAssignmentNotFound(
            AssignmentNotFoundException exception
    ) {
        return new ErrorResponse(
                HttpStatus.NOT_FOUND.value(),
                exception.getMessage()
        );
    }

    // Обрабатываю попытку использовать занятый номер урока.
    @ExceptionHandler(LessonOrderAlreadyExistsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleLessonOrderAlreadyExists(
            LessonOrderAlreadyExistsException exception
    ) {
        return new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                exception.getMessage()
        );
    }

    // Обрабатываю попытку использовать занятый номер задания.
    @ExceptionHandler(AssignmentOrderAlreadyExistsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleAssignmentOrderAlreadyExists(
            AssignmentOrderAlreadyExistsException exception
    ) {
        return new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                exception.getMessage()
        );
    }

    // Обрабатываю ошибки проверки входных данных.
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(
            MethodArgumentNotValidException exception
    ) {
        String message = exception.getBindingResult()
                .getFieldError()
                .getDefaultMessage();

        return new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                message
        );
    }

    // Обрабатываю попытку создать курс с уже существующим названием.
    @ExceptionHandler(CourseAlreadyExistsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleCourseAlreadyExists(
            CourseAlreadyExistsException exception
    ) {
        return new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                exception.getMessage()
        );
    }

    // Обрабатываю попытку создать раздел с уже существующим названием.
    @ExceptionHandler(CourseSectionAlreadyExistsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleCourseSectionAlreadyExists(
            CourseSectionAlreadyExistsException exception
    ) {
        return new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                exception.getMessage()
        );
    }

    // Обрабатываю попытку удалить раздел, в котором есть курсы.
    @ExceptionHandler(CourseSectionNotEmptyException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleCourseSectionNotEmpty(
            CourseSectionNotEmptyException exception
    ) {
        return new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                exception.getMessage()
        );
    }
}