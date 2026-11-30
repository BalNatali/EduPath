package ru.edupath.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.entity.CourseSection;

import java.util.List;
import java.util.Locale;

// Храню банк диагностических вопросов и правильные ответы на сервере.
@Service
public class DiagnosticQuestionService {

    private final List<Question> englishQuestions = List.of(
            new Question("english-1", "Грамматика",
                    "Choose the correct option: I ___ a student.",
                    List.of("am", "is", "are"), 0),

            new Question("english-2", "Лексика",
                    "What does the word “apple” mean?",
                    List.of("Яблоко", "Стол", "Окно"), 0),

            new Question("english-3", "Чтение",
                    "“She works in a library.” What does she do?",
                    List.of(
                            "Она работает в библиотеке",
                            "Она учится в школе",
                            "Она живёт рядом с библиотекой"
                    ), 0),

            new Question("english-4", "Грамматика",
                    "Choose the correct option: Yesterday we ___ home early.",
                    List.of("go", "went", "gone"), 1),

            new Question("english-5", "Грамматика",
                    "Choose the correct word: There isn't ___ milk in the fridge.",
                    List.of("some", "any", "many"), 1),

            new Question("english-6", "Лексика",
                    "What does the expression “look after” mean?",
                    List.of("Заботиться о ком-либо", "Искать что-либо", "Смотреть вверх"), 0),

            new Question("english-7", "Грамматика",
                    "Choose the correct option: If it rains tomorrow, we ___ at home.",
                    List.of("will stay", "stayed", "stay yesterday"), 0),

            new Question("english-8", "Чтение",
                    "“Although the weather was cold, they went swimming.” Why did they go swimming?",
                    List.of(
                            "Despite the cold weather",
                            "Because the weather was hot",
                            "They did not go swimming"
                    ), 0),

            new Question("english-9", "Грамматика",
                    "Choose the correct option: By the time we arrived, the film ___.",
                    List.of("has started", "had started", "starts"), 1),

            new Question("english-10", "Лексика",
                    "What does the word “reliable” mean?",
                    List.of("Надёжный", "Опасный", "Скучный"), 0),

            new Question("english-11", "Грамматика",
                    "Choose the correct option: If I ___ about the delay, I would have taken another train.",
                    List.of("knew", "had known", "would know"), 1),

            new Question("english-12", "Чтение",
                    "“The report was postponed because the team needed to verify the figures.” Why was the report postponed?",
                    List.of(
                            "The team needed to check the figures",
                            "The report had already been approved",
                            "The team had lost the report"
                    ), 0)
    );

    private final List<Question> programmingQuestions = List.of(
            new Question("programming-1", "Алгоритмы и циклы",
                    "Что такое алгоритм?",
                    List.of(
                            "Последовательность действий для решения задачи",
                            "Название компьютерной игры",
                            "Устройство для хранения файлов"
                    ), 0),

            new Question("programming-2", "Scratch и переменные",
                    "Какой блок в Scratch обычно запускает сценарий по нажатию на зелёный флаг?",
                    List.of(
                            "Блок-событие «Когда флаг нажат»",
                            "Блок движения",
                            "Блок изменения размера"
                    ), 0),

            new Question("programming-3", "Условия и логика",
                    "Какой результат у выражения 3 > 5?",
                    List.of("Истина", "Ложь", "Ошибка"), 1),

            new Question("programming-4", "Scratch и переменные",
                    "Для чего нужна переменная в программе?",
                    List.of(
                            "Для хранения значения, которое можно использовать и изменять",
                            "Только для запуска звука",
                            "Для подключения компьютера к интернету"
                    ), 0),

            new Question("programming-5", "Алгоритмы и циклы",
                    "Команда повторяется 3 раза. Сколько раз выполнится действие внутри цикла?",
                    List.of("2 раза", "3 раза", "4 раза"), 1),

            new Question("programming-6", "Scratch и переменные",
                    "Что делает блок Scratch «повторить 10 раз»?",
                    List.of(
                            "Выполняет вложенные команды десять раз",
                            "Создаёт десять персонажей",
                            "Останавливает программу через десять секунд"
                    ), 0),

            new Question("programming-7", "Условия и логика",
                    "В программе проверяется условие x > 5. Чему равен x, если условие истинно?",
                    List.of("3", "5", "7"), 2),

            new Question("programming-8", "Scratch и переменные",
                    "Переменная x равна 2. Затем выполняется команда x = x + 3. Чему равна x?",
                    List.of("2", "3", "5"), 2),

            new Question("programming-9", "Алгоритмы и циклы",
                    "Цикл повторяется 4 раза. В каждом повторении персонаж проходит 2 шага. Сколько шагов он пройдёт всего?",
                    List.of("6", "8", "10"), 1),

            new Question("programming-10", "Алгоритмы и циклы",
                    "Что делает бесконечный цикл (например, «всегда» в Scratch)?",
                    List.of(
                            "Повторяет команды, пока выполнение не будет остановлено",
                            "Выполняет команды только один раз",
                            "Удаляет все переменные"
                    ), 0),

            new Question("programming-11", "Условия и логика",
                    "Проверяется условие x > 10. Если x равно 10, какая ветка условия выполнится?",
                    List.of(
                            "Ветка, если условие истинно",
                            "Ветка иначе, если она предусмотрена",
                            "Обе ветки одновременно"
                    ), 1),

            new Question("programming-12", "Условия и логика",
                    "Нужно увеличивать счёт на 1 при каждом нажатии. Сейчас программа каждый раз присваивает score = 1. Как исправить?",
                    List.of(
                            "score = score + 1",
                            "score = 0",
                            "score = score - 1"
                    ), 0)
    );

    // Определяю банк вопросов по явно заданному направлению обучения.
    public List<Question> getQuestionBank(CourseSection section) {

        String name = section.getName()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (name.contains("иностран")
                || name.contains("англ")
                || name.contains("язык")) {
            return englishQuestions;
        }

        if (name.contains("программ")) {
            return programmingQuestions;
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Для этого направления пока не настроена входная диагностика"
        );
    }

    // Передаю клиенту вопросы и варианты без правильных ответов.
    public List<PublicQuestion> getPublicQuestions(CourseSection section) {
        return getQuestionBank(section).stream()
                .map(question -> new PublicQuestion(
                        question.id(),
                        question.topic(),
                        question.text(),
                        question.options()
                ))
                .toList();
    }

    public record Question(
            String id,
            String topic,
            String text,
            List<String> options,
            int correctOption
    ) {
    }

    public record PublicQuestion(
            String id,
            String topic,
            String text,
            List<String> options
    ) {
    }
}
