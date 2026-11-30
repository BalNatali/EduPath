package ru.edupath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void studentCannotOpenAssignmentAdminDetails() throws Exception {
        mockMvc.perform(get("/api/assignments/1/admin-details")
                        .with(user("student").roles("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherCannotOpenAssignmentAdminDetails() throws Exception {
        mockMvc.perform(get("/api/assignments/1/admin-details")
                        .with(user("teacher").roles("TEACHER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void userWithoutAuthenticationCannotOpenAssignmentAdminDetails() throws Exception {
        mockMvc.perform(get("/api/assignments/1/admin-details"))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentCannotListAdministrativeUsers() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                        .with(user("student").roles("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherWithoutPermissionCannotListAdministrativeUsers() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                        .with(user("teacher").roles("TEACHER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousUserCannotReadAssignment() throws Exception {
        mockMvc.perform(get("/api/assignments/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousUserCannotReadLessonsOrLessonAssignments() throws Exception {
        mockMvc.perform(get("/api/lessons/1"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/lessons/1/assignments"))
                .andExpect(status().isForbidden());
    }

    @Test
    void parentCannotSubmitAnswers() throws Exception {
        mockMvc.perform(post("/api/assignments/1/check")
                        .with(user("parent").roles("PARENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answer\":\"x\"}"))
                .andExpect(status().isForbidden());
    }
}
