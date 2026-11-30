
package ru.edupath.service;

import org.springframework.stereotype.Service;
import ru.edupath.entity.UserScheduleHistory;
import ru.edupath.entity.UserSchedulePreference;
import ru.edupath.repository.UserScheduleHistoryRepository;
import ru.edupath.repository.UserSchedulePreferenceRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

// Определяю учебные дни по истории расписания ученика.
@Service
public class ScheduleStreakService {

    private final UserScheduleHistoryRepository historyRepository;
    private final UserSchedulePreferenceRepository preferenceRepository;

    public ScheduleStreakService(
            UserScheduleHistoryRepository historyRepository,
            UserSchedulePreferenceRepository preferenceRepository
    ) {
        this.historyRepository = historyRepository;
        this.preferenceRepository = preferenceRepository;
    }

    // Проверяю, является ли указанная дата учебным днём.
    public boolean isStudyDay(Long userId, LocalDate date) {
        if (userId == null || date == null) {
            return false;
        }

        List<UserScheduleHistory> history =
                historyRepository.findAllByUser_IdOrderByEffectiveFromAsc(
                        userId
                );

        if (!history.isEmpty()) {
            UserScheduleHistory applicable = null;

            // Нахожу последнюю версию расписания, действовавшую на эту дату.
            for (UserScheduleHistory item : history) {
                if (item.getEffectiveFrom() == null) {
                    continue;
                }

                if (!item.getEffectiveFrom().isAfter(date)) {
                    applicable = item;
                } else {
                    break;
                }
            }

            // Не применяю первую запись к датам до её начала.
            if (applicable == null) {
                return false;
            }

            return parseDays(applicable.getDaysOfWeek())
                    .contains(date.getDayOfWeek());
        }

        // Для учеников без истории использую текущие предпочтения.
        return preferenceRepository.findByUser_Id(userId)
                .map(preference ->
                        parseDays(preference.getDaysOfWeek())
                                .contains(date.getDayOfWeek())
                )
                // До настройки расписания сохраняю прежнее поведение.
                .orElse(true);
    }

    // Считаю пропущенные учебные дни между двумя датами включительно.
    public int countMissedStudyDays(
            Long userId,
            LocalDate from,
            LocalDate to
    ) {
        if (from == null || to == null || from.isAfter(to)) {
            return 0;
        }

        int missedDays = 0;
        LocalDate date = from;

        while (!date.isAfter(to)) {
            if (isStudyDay(userId, date)) {
                missedDays++;
            }

            date = date.plusDays(1);
        }

        return missedDays;
    }

    // Преобразую сохранённые дни недели в набор значений.
    private Set<DayOfWeek> parseDays(String daysOfWeek) {
        if (daysOfWeek == null || daysOfWeek.isBlank()) {
            return Set.of();
        }

        return Arrays.stream(daysOfWeek.split(","))
                .filter(value -> !value.isBlank())
                .map(String::trim)
                .map(DayOfWeek::valueOf)
                .collect(Collectors.toSet());
    }
}
