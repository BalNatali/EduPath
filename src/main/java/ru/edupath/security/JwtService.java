
package ru.edupath.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.time.Duration;

@Service
public class JwtService {

    // Ограничиваю срок действия токена просмотра видео, чтобы ссылка быстро переставала работать.
    private static final long VIDEO_TOKEN_DURATION_MS = Duration.ofMinutes(30).toMillis();

    private final SecretKey secretKey;
    private final long expirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs
    ) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);

        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                    "JWT secret должен содержать не менее 32 байт"
            );
        }

        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        // Срок сессии задаётся настройкой, чтобы потерянный токен не действовал бесконечно.
        this.expirationMs = expirationMs;
    }

    public String generateToken(String email, String role) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(now)
                .expiration(expiration)
                .signWith(secretKey)
                .compact();
    }

    // Выдаю временную ссылку только на конкретное видео урока.
    public String generateLessonVideoToken(String email, Long lessonId) {
        Date now = new Date();
        return Jwts.builder()
                .subject(email)
                .claim("purpose", "lesson-video")
                .claim("lessonId", lessonId)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + VIDEO_TOKEN_DURATION_MS))
                .signWith(secretKey)
                .compact();
    }

    // Проверяю подпись, назначение, срок действия и идентификатор урока.
    public boolean isLessonVideoTokenValid(String token, Long lessonId) {
        try {
            Claims claims = extractClaims(token);
            Object tokenLessonIdValue = claims.get("lessonId");
            Number tokenLessonId = tokenLessonIdValue instanceof Number
                    ? (Number) tokenLessonIdValue : null;
            return "lesson-video".equals(claims.get("purpose", String.class))
                    && tokenLessonId != null
                    && tokenLessonId.longValue() == lessonId
                    && claims.getSubject() != null
                    && claims.getExpiration() != null
                    && claims.getExpiration().after(new Date());
        } catch (Exception exception) {
            return false;
        }
    }

    public String extractEmail(String token) {
        return extractClaims(token).getSubject();
    }

    public String extractRole(String token) {
        return extractClaims(token).get("role", String.class);
    }

    // Принимаю как токен входа только обычные токены без назначения.
    // Токен для видео уроков передаётся в адресе, поэтому им нельзя пользоваться для остального API.
    public boolean isTokenValid(String token) {
        try {
            Claims claims = extractClaims(token);
            return claims.get("purpose") == null
                    && claims.getSubject() != null
                    && claims.getExpiration() != null
                    && claims.getExpiration().after(new Date());
        } catch (Exception exception) {
            return false;
        }
    }

    private Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
