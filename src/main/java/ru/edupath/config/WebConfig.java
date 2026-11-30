package ru.edupath.config;

import java.nio.file.Path;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Настраиваю отображение публичных учебных материалов платформы.
@Configuration
public class WebConfig implements WebMvcConfigurer {

    // Определяю папку для публичных вложений заданий.
    private static final String ASSIGNMENT_UPLOAD_DIRECTORY =
            Path.of("uploads", "assignments")
                    .toAbsolutePath()
                    .normalize()
                    .toUri()
                    .toString();

    // Определяю папку для изображений разделов.
    private static final String SECTION_UPLOAD_DIRECTORY =
            Path.of("uploads", "sections")
                    .toAbsolutePath()
                    .normalize()
                    .toUri()
                    .toString();

    // Определяю папку для обложек курсов.
    private static final String COURSE_UPLOAD_DIRECTORY =
            Path.of("uploads", "courses")
                    .toAbsolutePath()
                    .normalize()
                    .toUri()
                    .toString();

    // Определяю папку для изображений уроков.
    private static final String LESSON_IMAGE_UPLOAD_DIRECTORY =
            Path.of("uploads", "lessons", "images")
                    .toAbsolutePath()
                    .normalize()
                    .toUri()
                    .toString();

    // Открываю только публичные учебные материалы.
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {

        // Открываю файлы непосредственно из папки заданий.
        // Не открываю вложенную папку с ответами учеников.
        registry.addResourceHandler("/uploads/assignments/*")
                .addResourceLocations(ASSIGNMENT_UPLOAD_DIRECTORY);

        // Открываю изображения разделов.
        registry.addResourceHandler("/uploads/sections/**")
                .addResourceLocations(SECTION_UPLOAD_DIRECTORY);

        // Открываю обложки курсов.
        registry.addResourceHandler("/uploads/courses/**")
                .addResourceLocations(COURSE_UPLOAD_DIRECTORY);

        // Открываю изображения уроков.
        registry.addResourceHandler("/uploads/lessons/images/**")
                .addResourceLocations(LESSON_IMAGE_UPLOAD_DIRECTORY);

    }
}
