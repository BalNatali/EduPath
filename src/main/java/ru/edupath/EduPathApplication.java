package ru.edupath;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

// Запускаю приложение и включаю плановые фоновые задачи.
@SpringBootApplication
@EnableScheduling
public class EduPathApplication {

    public static void main(String[] args) {
        SpringApplication.run(EduPathApplication.class, args);
    }
}