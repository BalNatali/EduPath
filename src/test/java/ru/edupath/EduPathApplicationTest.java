package ru.edupath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class EduPathApplicationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoads() {
        // Проверяю, что приложение запускается в тестовом окружении.
    }

    @Test
    void getAllCoursesReturnsCreatedCourse() throws Exception {
        // Создаю курс и проверяю, что он попадает в общий список курсов.
        String title = "Курс для списка " + UUID.randomUUID();

        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(courseJson(title)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(title)));
    }

    @Test
    void getNonExistingCourseReturnsNotFound() throws Exception {
        // Проверяю ответ, если запрошенный курс не существует.
        mockMvc.perform(get("/api/courses/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void creatingDuplicateCourseReturnsConflict() throws Exception {
        // Проверяю, что нельзя создать курс с уже существующим названием.
        String title = "Курс-дубликат " + UUID.randomUUID();

        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(courseJson(title)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(courseJson(title)))
                .andExpect(status().isConflict());
    }

    @Test
    void creatingCourseReturnsCreatedCourse() throws Exception {
        // Создаю курс с уникальным названием и проверяю ответ.
        String courseJson = """
                {
                    "title": "Тестовый курс %s",
                    "description": "Курс для проверки API"
                }
                """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(courseJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").exists());
    }

    @Test
    void creatingCourseWithoutTitleReturnsBadRequest() throws Exception {
        // Проверяю, что курс без названия не создаётся.
        String courseJson = """
                {
                    "title": "   ",
                    "description": "Курс без названия"
                }
                """;

        mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(courseJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updatingCourseReturnsUpdatedCourse() throws Exception {
        // Создаю отдельный курс для проверки обновления.
        String uniqueTitle = "Курс для обновления " + UUID.randomUUID();

        String createJson = """
                {
                    "title": "%s",
                    "description": "Старое описание"
                }
                """.formatted(uniqueTitle);

        String response = mockMvc.perform(post("/api/courses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Получаю идентификатор созданного курса из ответа.
        com.fasterxml.jackson.databind.ObjectMapper objectMapper =
                new com.fasterxml.jackson.databind.ObjectMapper();

        Long courseId = objectMapper.readTree(response)
                .get("id")
                .asLong();

        // Обновляю курс и проверяю результат.
        String updateJson = """
                {
                    "title": "%s",
                    "description": "Новое описание"
                }
                """.formatted(uniqueTitle);

        mockMvc.perform(put("/api/courses/" + courseId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(uniqueTitle))
                .andExpect(jsonPath("$.description").value("Новое описание"));
    }

    // Формирую JSON курса с указанным названием.
    private String courseJson(String title) {
        return """
                {
                    "title": "%s",
                    "description": "Курс для проверки API"
                }
                """.formatted(title);
    }
}
