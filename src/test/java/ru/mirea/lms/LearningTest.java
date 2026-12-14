package ru.mirea.lms;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:lms;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
    "TEACHER_PASSWORD=example123"
})
@AutoConfigureMockMvc
@Transactional
class LearningTest {
    @Autowired MockMvc mvc;
    @Autowired Accounts accounts;
    @Autowired LearningService service;
    @Autowired Enrollments enrollments;
    @Autowired Assignments assignments;
    @Autowired Submissions submissions;

    Account account(String name, String role) {
        Account a = new Account();
        a.email = name + "@lms.local";
        a.name = name;
        a.role = role;
        a.passwordHash = "unused";
        return accounts.save(a);
    }

    @Test
    void registrationCannotGrantTeacherRights() throws Exception {
        mvc.perform(post("/register").with(csrf()).param("email", "Test@lms.local")
                .param("name", "Test").param("password", "password123").param("role", "TEACHER"))
            .andExpect(redirectedUrl("/login?created"));
        Account student = accounts.findByEmail("test@lms.local").orElseThrow();
        assertThat(student.role).isEqualTo("STUDENT");
        assertThat(student.passwordHash).isNotEqualTo("password123");
        mvc.perform(post("/teach/courses").with(user(student.email).roles("STUDENT")).with(csrf()))
            .andExpect(status().isForbidden());
    }

    @Test
    void courseAccessAndFeedback() throws Exception {
        Account teacher = account("owner", "TEACHER");
        Account other = account("other", "TEACHER");
        Account student = account("alice", "STUDENT");
        Account peer = account("bob", "STUDENT");
        Course c = service.create(teacher, "Hidden course", "Intro");
        service.addAssignment(teacher, c.id, "Question", "Explain");
        Long task = assignments.findAll().getFirst().id;
        var alice = user(student.email).roles("STUDENT");
        var stranger = user(other.email).roles("TEACHER");
        mvc.perform(get("/").with(alice)).andExpect(content().string(not(containsString(c.title))));
        mvc.perform(post("/study/{id}/enroll", c.id).with(alice).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/teach/{id}/edit", c.id).with(stranger).with(csrf())
            .param("title", "Changed").param("description", "Changed")).andExpect(status().isForbidden());
        service.publish(teacher, c.id);
        mvc.perform(get("/assignments/{id}", task).with(alice)).andExpect(status().isForbidden());
        for (int i = 0; i < 2; i++)
            mvc.perform(post("/study/{id}/enroll", c.id).with(alice).with(csrf())).andExpect(status().is3xxRedirection());
        assertThat(enrollments.count()).isEqualTo(1);
        service.enroll(peer, c.id);
        mvc.perform(post("/study/{id}/submit", task).with(alice).with(csrf()).param("answer", "Private answer"))
            .andExpect(status().is3xxRedirection());
        Long work = submissions.findAll().getFirst().id;
        mvc.perform(post("/teach/submissions/{id}/grade", work).with(stranger).with(csrf())
            .param("grade", "88").param("feedback", "OK")).andExpect(status().isForbidden());
        mvc.perform(post("/teach/submissions/{id}/grade", work).with(user(teacher.email).roles("TEACHER")).with(csrf())
            .param("grade", "88").param("feedback", "Well done")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/assignments/{id}", task).with(alice))
            .andExpect(content().string(containsString("Well done")));
        mvc.perform(get("/assignments/{id}", task).with(user(peer.email).roles("STUDENT")))
            .andExpect(content().string(not(containsString("Private answer"))))
            .andExpect(content().string(not(containsString("Well done"))));
    }
}
