package ru.edupath;

import org.junit.jupiter.api.Test;
import ru.edupath.security.JwtService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Проверяю, что токен входа и токен просмотра видео не подменяют друг друга.
class JwtServiceTest {

    private static final String SECRET = "EduPathTestSecretKeyForJwtSigning2026Secure";

    private final JwtService jwtService = new JwtService(SECRET, 86_400_000L);

    @Test
    void ordinaryLoginTokenIsValidForApi() {
        String token = jwtService.generateToken("student@example.com", "STUDENT");

        assertTrue(jwtService.isTokenValid(token));
        assertEquals("student@example.com", jwtService.extractEmail(token));
    }

    @Test
    void videoTokenCannotBeUsedAsLoginToken() {
        String videoToken = jwtService.generateLessonVideoToken("student@example.com", 7L);

        assertFalse(jwtService.isTokenValid(videoToken),
                "Токен из адреса видео не должен давать доступ к остальному API");
    }

    @Test
    void videoTokenIsValidOnlyForItsLesson() {
        String videoToken = jwtService.generateLessonVideoToken("student@example.com", 7L);

        assertTrue(jwtService.isLessonVideoTokenValid(videoToken, 7L));
        assertFalse(jwtService.isLessonVideoTokenValid(videoToken, 8L));
    }

    @Test
    void loginTokenCannotBeUsedAsVideoToken() {
        String loginToken = jwtService.generateToken("student@example.com", "STUDENT");

        assertFalse(jwtService.isLessonVideoTokenValid(loginToken, 7L));
    }

    @Test
    void garbageTokenIsRejected() {
        assertFalse(jwtService.isTokenValid("not-a-token"));
        assertFalse(jwtService.isLessonVideoTokenValid("not-a-token", 7L));
    }

    @Test
    void shortSecretIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("short", 1000L));
    }
}
