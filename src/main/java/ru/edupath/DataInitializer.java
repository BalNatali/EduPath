
package ru.edupath;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;
import ru.edupath.repository.UserRepository;

import java.util.Locale;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initDatabase(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${EDUPATH_ADMIN_EMAIL:}") String adminEmail,
            @Value("${EDUPATH_ADMIN_PASSWORD:}") String adminPassword
    ) {
        return args -> {
            boolean emailProvided = !adminEmail.isBlank();
            boolean passwordProvided = !adminPassword.isBlank();

            if (!emailProvided && !passwordProvided) {
                return;
            }

            if (!emailProvided || !passwordProvided) {
                throw new IllegalStateException(
                        "Задайте EDUPATH_ADMIN_EMAIL и EDUPATH_ADMIN_PASSWORD"
                );
            }

            String normalizedEmail = adminEmail
                    .trim()
                    .toLowerCase(Locale.ROOT);

            if (adminPassword.length() < 8) {
                throw new IllegalStateException(
                        "Пароль администратора должен содержать "
                                + "не менее 8 символов"
                );
            }

            var existingUser = userRepository
                    .findByEmailIgnoreCase(normalizedEmail);

            if (existingUser.isPresent()) {
                if (existingUser.get().getRole() != UserRole.ADMIN) {
                    throw new IllegalStateException(
                            "Этот email уже принадлежит аккаунту "
                                    + "без роли администратора"
                    );
                }

                return;
            }

            User admin = new User();
            admin.setFullName("Администратор EduPath");
            admin.setEmail(normalizedEmail);
            admin.setPasswordHash(
                    passwordEncoder.encode(adminPassword)
            );
            admin.setRole(UserRole.ADMIN);

            userRepository.save(admin);

            System.out.println(
                    "Аккаунт администратора успешно создан."
            );
        };
    }
}
