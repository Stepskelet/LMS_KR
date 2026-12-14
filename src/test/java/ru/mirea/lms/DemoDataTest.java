package ru.mirea.lms;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:demo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
    "TEACHER_PASSWORD=example123", "lms.demo=true"
})
class DemoDataTest {
    @Test
    void repeatedImportPreservesContentAndStudentStatuses(
            @Autowired DemoData demo, @Autowired Accounts users, @Autowired Courses courses,
            @Autowired Assignments tasks, @Autowired Submissions answers, @Autowired Lessons lessons) throws Exception {
        demo.run(null);
        assertThat(courses.count()).isEqualTo(7);
        assertThat(courses.findByPublishedTrueOrderByIdDesc()).hasSize(6);
        assertThat(lessons.count()).isEqualTo(19);
        assertThat(tasks.count()).isEqualTo(10);
        assertThat(answers.count()).isEqualTo(9);
        Account student = users.findByEmail("student@lms.local").orElseThrow();
        var entries = tasks.dashboard(student.id, false);
        assertThat(entries).hasSize(6);
        assertThat(entries.stream().filter(t -> t.getPending() > 0).count()).isEqualTo(1);
        assertThat(entries.stream().filter(t -> t.getGrade() != null).count()).isEqualTo(2);
    }
}
