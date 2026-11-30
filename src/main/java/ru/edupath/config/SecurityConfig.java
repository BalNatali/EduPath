package ru.edupath.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import ru.edupath.security.JwtAuthenticationFilter;

import java.util.List;

// Настраиваю правила доступа к API платформы.
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // Перечисляю роли, которым доступен личный учебный кабинет.
    private static final String[] LEARNER_CABINET_ROLES = {
            "STUDENT",
            "ADULT_STUDENT",
            "TEACHER",
            "MANAGER",
            "LEADERSHIP",
            "ADMIN"
    };

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final List<String> allowedOrigins;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            @Value("${app.cors.allowed-origins:http://localhost:5173}") List<String> allowedOrigins
    ) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.allowedOrigins = allowedOrigins;
    }

    // Использую BCrypt для безопасного хранения паролей.
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Разрешаю frontend обращаться к backend только с адресов из настройки CORS.
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(allowedOrigins);

        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        );

        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    // Проверяю роль и отдельные разрешения для защищённых API.
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth

                        .requestMatchers("/api/auth/**").permitAll()

                        // Принимаю заявки с публичной формы без авторизации.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/public/leads"
                        ).permitAll()

                        // История попыток доступна ученику, сотрудникам и администратору.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/assignments/attempts/my"
                        ).hasAnyRole(LEARNER_CABINET_ROLES)

                        // История попыток ребёнка доступна родителю.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/assignments/children/*/attempts"
                        ).hasRole("PARENT")

                        // Ответы отправляют ученики, сотрудники и администратор; родитель только наблюдает.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/assignments/*/check"
                        ).hasAnyRole(LEARNER_CABINET_ROLES)

                        // Разрешаю владельцу учебного кабинета прикреплять файл к ответу.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/assignments/*/submission-file"
                        ).hasAnyRole(LEARNER_CABINET_ROLES)

                        // Загрузка изображений и файлов заданий доступна по разрешению.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/assignments/*/image",
                                "/api/assignments/additional-image",
                                "/api/assignments/*/feedback-correct",
                                "/api/assignments/*/feedback-incorrect",
                                "/api/assignments/*/file"
                        ).hasAuthority("PERM_MANAGE_ASSIGNMENTS")

                        // Создание заданий доступно ADMIN.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/lessons/*/assignments"
                        ).hasAuthority("PERM_MANAGE_ASSIGNMENTS")

                        // Ссылку на видео выдаю только авторизованному пользователю.
                        .requestMatchers(HttpMethod.GET, "/api/lessons/*/video/access")
                        .authenticated()

                        // Поток доступен только по короткоживущему подписанному токену, проверяемому контроллером.
                        .requestMatchers(HttpMethod.GET, "/api/lessons/*/video/stream")
                        .permitAll()

                        // Защищаю материалы уроков от публичного доступа.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/lessons/*/materials",
                                "/api/lessons/*/materials/*/download",
                                "/api/lessons/*/materials/legacy-download"
                        ).authenticated()

                        // Полные настройки заданий доступны только сотрудникам с правом управления заданиями.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/assignments/*/admin-details"
                        ).hasAuthority("PERM_MANAGE_ASSIGNMENTS")

                        // Защищаю скачивание файлов заданий проверкой доступа в контроллере.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/assignments/*/files/*/download",
                                "/api/assignments/*/file/download"
                        ).authenticated()

                        // Разрешаю публичное получение справочной информации.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/courses",
                                "/api/courses/*",
                                "/api/course-sections",
                                "/api/course-sections/*"
                        ).permitAll()

                        // Структуру уроков и задания открываю только после входа,
                        // а доступ к конкретному курсу проверяет CourseAccessService.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/courses/*/lessons",
                                "/api/lessons/*",
                                "/api/lessons/*/assignments",
                                "/api/assignments/*"
                        ).authenticated()

                        // Разрешаю управление курсами и разделами по отдельному праву.
                        .requestMatchers("/api/courses", "/api/courses/**", "/api/course-sections", "/api/course-sections/**").hasAuthority("PERM_MANAGE_COURSES")
                        // Разрешаю управление уроками по отдельному праву.
                        .requestMatchers("/api/lessons", "/api/lessons/**").hasAuthority("PERM_MANAGE_LESSONS")
                        // Разрешаю управление заданиями по отдельному праву.
                        .requestMatchers("/api/assignments", "/api/assignments/**").hasAuthority("PERM_MANAGE_ASSIGNMENTS")

                        // Проверка ученических работ доступна сотрудникам.
                        .requestMatchers(
                                "/api/admin/assignment-reviews/**"
                        ).hasAuthority("PERM_MANAGE_ASSIGNMENTS")

                        // Общий поиск курсов и уроков нужен для назначения доступа и расписания.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/admin/users/courses/search",
                                "/api/admin/users/courses/*/lessons/search",
                                "/api/admin/users/lessons/*/assignments/search"
                        ).hasAnyAuthority(
                                "PERM_MANAGE_COURSE_ACCESS",
                                "PERM_MANAGE_SCHEDULES"
                        )

                        // Доступы к курсам изменяются только при наличии отдельного разрешения.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/admin/users/*/course-access"
                        ).hasAuthority("PERM_MANAGE_COURSE_ACCESS")
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/admin/users/*/course-access"
                        ).hasAuthority("PERM_MANAGE_COURSE_ACCESS")
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/admin/users/*/course-access/**"
                        ).hasAuthority("PERM_MANAGE_COURSE_ACCESS")
                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/admin/users/*/course-access/**"
                        ).hasAuthority("PERM_MANAGE_COURSE_ACCESS")
                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/admin/users/*/course-access"
                        ).hasAuthority("PERM_MANAGE_COURSE_ACCESS")

                        // Персональное расписание доступно только сотрудникам с соответствующим правом.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/admin/users/*/schedule",
                                "/api/admin/users/*/schedule/**"
                        ).hasAuthority("PERM_MANAGE_SCHEDULES")
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/admin/users/*/schedule",
                                "/api/admin/users/*/schedule/**"
                        ).hasAuthority("PERM_MANAGE_SCHEDULES")
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/admin/users/*/schedule/**"
                        ).hasAuthority("PERM_MANAGE_SCHEDULES")
                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/admin/users/*/schedule",
                                "/api/admin/users/*/schedule/**"
                        ).hasAuthority("PERM_MANAGE_SCHEDULES")

                        // История попыток доступна сотрудникам с правом проверки работ.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/admin/users/*/assignment-attempts"
                        ).hasAuthority("PERM_MANAGE_ASSIGNMENTS")

                        // Просмотр списка и карточки разрешён по любому профильному праву.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/admin/users",
                                "/api/admin/users/*"
                        ).hasAnyAuthority(
                                "PERM_MANAGE_USERS",
                                "PERM_MANAGE_STAFF",
                                "PERM_MANAGE_COURSE_ACCESS",
                                "PERM_MANAGE_SCHEDULES",
                                "PERM_MANAGE_ASSIGNMENTS"
                        )

                        // Создание, изменение и удаление аккаунтов требуют права управления пользователями или сотрудниками.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/admin/users"
                        ).hasAnyAuthority("PERM_MANAGE_USERS", "PERM_MANAGE_STAFF")
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/admin/users/*",
                                "/api/admin/users/*/password"
                        ).hasAnyAuthority("PERM_MANAGE_USERS", "PERM_MANAGE_STAFF")
                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/admin/users/*"
                        ).hasAnyAuthority("PERM_MANAGE_USERS", "PERM_MANAGE_STAFF")
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/admin/users/*/deletion-preview"
                        ).hasAnyAuthority("PERM_MANAGE_USERS", "PERM_MANAGE_STAFF")

                        // Неизвестные маршруты пользователей остаются закрытыми.
                        .requestMatchers("/api/admin/users/**")
                        .hasAnyAuthority("PERM_MANAGE_USERS", "PERM_MANAGE_STAFF")

                        // Назначение уроков и заданий доступно по отдельному разрешению.
                        .requestMatchers("/api/admin/learning-assignments/**")
                        .hasAuthority("PERM_MANAGE_ASSIGNMENTS")

                        // Настройки адаптивного обучения доступны сотрудникам с правом управления расписанием.
                        .requestMatchers(
                                "/api/admin/adaptive-learning-settings",
                                "/api/admin/adaptive-learning-settings/**"
                        ).hasAuthority("PERM_MANAGE_SCHEDULES")

                        // Остальные административные API закрыты для ADMIN.
                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")

                        // Открываю только публичные учебные материалы.
                        .requestMatchers(
                                "/uploads/assignments/*",
                                "/uploads/sections/**",
                                "/uploads/courses/**",
                                "/uploads/lessons/images/**"
                        ).permitAll()

                        // Файлы ученических работ и обратной связи не раздаю публично.
                        .requestMatchers(
                                "/uploads/assignments/files/**",
                                "/uploads/teacher-feedback/**"
                        ).authenticated()

                        .requestMatchers("/error").permitAll()

                        .anyRequest().authenticated()
                )
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }
}
