package ru.edupath;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;

// Останавливаю запуск тестов, если они подключены не к тестовой базе.
public class TestDatabaseGuard implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(
            ConfigurableEnvironment environment,
            SpringApplication application
    ) {
        String url = environment.getProperty("spring.datasource.url", "");

        // Проверяю имя базы в адресе подключения, чтобы тесты не затронули рабочие данные.
        String databaseName = url.substring(url.lastIndexOf('/') + 1);
        int queryStart = databaseName.indexOf('?');

        if (queryStart >= 0) {
            databaseName = databaseName.substring(0, queryStart);
        }

        if (!databaseName.endsWith("_test")) {
            throw new IllegalStateException(
                    "Тесты можно запускать только на базе с именем, заканчивающимся на _test. "
                            + "Сейчас указана база: " + databaseName
            );
        }
    }
}
