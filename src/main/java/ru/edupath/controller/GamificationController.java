package ru.edupath.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.edupath.dto.AchievementResponse;
import ru.edupath.dto.GamificationResponse;
import ru.edupath.service.AchievementQueryService;
import ru.edupath.service.GamificationQueryService;

import java.util.List;

// Предоставляю API игровых показателей и достижений ученика.
@RestController
@RequestMapping("/api/gamification")
public class GamificationController {

    private final GamificationQueryService gamificationQueryService;
    private final AchievementQueryService achievementQueryService;

    public GamificationController(
            GamificationQueryService gamificationQueryService,
            AchievementQueryService achievementQueryService
    ) {
        this.gamificationQueryService = gamificationQueryService;
        this.achievementQueryService = achievementQueryService;
    }

    // Получаю email текущего авторизованного пользователя.
    private String getCurrentEmail() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Необходимо войти в аккаунт"
            );
        }

        return authentication.getName();
    }

    // Возвращаю игровые показатели текущего ученика.
    @GetMapping("/me")
    public GamificationResponse getMyGamification() {
        return gamificationQueryService.getMyGamification(
                getCurrentEmail()
        );
    }

    // Возвращаю каталог достижений и прогресс текущего ученика.
    @GetMapping("/achievements")
    public List<AchievementResponse> getMyAchievements() {
        return achievementQueryService.getMyAchievements(
                getCurrentEmail()
        );
    }
}
