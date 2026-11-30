package ru.edupath.util;

import ru.edupath.entity.User;

import java.time.LocalDate;
import java.time.ZoneId;

// Определяю локальное время и календарную дату конкретного ученика.
public final class UserTimeZone {

    private static final ZoneId DEFAULT_ZONE =
            ZoneId.of("Europe/Moscow");

    private UserTimeZone() {
    }

    // Получаю часовой пояс ученика или использую резервный.
    public static ZoneId zoneId(User user) {
        if (user == null
                || user.getTimeZone() == null
                || user.getTimeZone().isBlank()) {
            return DEFAULT_ZONE;
        }

        try {
            return ZoneId.of(user.getTimeZone());
        } catch (Exception exception) {
            return DEFAULT_ZONE;
        }
    }

    // Получаю сегодняшнюю дату по локальному времени ученика.
    public static LocalDate today(User user) {
        return LocalDate.now(zoneId(user));
    }
}
