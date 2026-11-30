package ru.edupath.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Запускаю автоматическое обновление этапов воронки учеников.
@Component
public class StudentDealStageScheduler {

    private final StudentDealService studentDealService;

    public StudentDealStageScheduler(
            StudentDealService studentDealService
    ) {
        this.studentDealService = studentDealService;
    }

    // Проверяю сроки доступа каждый день в 00:05 по московскому времени.
    @Scheduled(cron = "0 5 0 * * *", zone = "Europe/Moscow")
    public void updateStudentStages() {
        studentDealService.refreshAutomaticStages();
    }
}