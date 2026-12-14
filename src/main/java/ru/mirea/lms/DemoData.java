package ru.mirea.lms;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(2)
@ConditionalOnProperty(name = "lms.demo", havingValue = "true")
class DemoData implements ApplicationRunner {
    record Material(String title, String body) {}
    record Task(String title, String body, String answer, String feedback) {}
    record Sample(String title, String description, List<Material> lessons, List<Task> tasks) {}

    private final Accounts accounts;
    private final Courses courses;
    private final Lessons lessons;
    private final Assignments tasks;
    private final Submissions works;
    private final LearningService service;
    private final PasswordEncoder encoder;
    private final JdbcTemplate db;
    private final ObjectMapper mapper;

    DemoData(Accounts accounts, Courses courses, Lessons lessons, Assignments tasks, Submissions works,
             LearningService service, PasswordEncoder encoder, JdbcTemplate db, ObjectMapper mapper) {
        this.accounts = accounts;
        this.courses = courses;
        this.lessons = lessons;
        this.tasks = tasks;
        this.works = works;
        this.service = service;
        this.encoder = encoder;
        this.db = db;
        this.mapper = mapper;
    }

    private Account student(String login, String name, String password) {
        return accounts.findByEmail(login + "@lms.local").orElseGet(() -> {
            Account a = new Account();
            a.email = login + "@lms.local";
            a.name = name;
            a.passwordHash = encoder.encode(password);
            a.role = "STUDENT";
            return accounts.save(a);
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) throws IOException {
        if (db.queryForObject("select count(*) from demo_imports where version=1", Integer.class) > 0) return;
        db.update("insert into demo_imports values (1)");
        Account teacher = accounts.findByEmail("teacher@lms.local").orElseThrow();
        Account main = student("student", "Студент", "Student2026");
        List<Account> group = new ArrayList<>();
        String[] names = {"Анна Лебедева", "Илья Орлов", "Дарья Соколова", "Марк Волков", "София Белова"};
        for (int i = 0; i < names.length; i++) {
            group.add(student("demo" + i, names[i], UUID.randomUUID().toString()));
        }
        Sample[] samples = mapper.readValue(getClass().getResourceAsStream("/demo.json"), Sample[].class);
        for (int i = 0; i < samples.length; i++) {
            Sample sample = samples[i];
            Course course = courses.findByTeacherIdOrderByIdDesc(teacher.id).stream()
                .filter(c -> c.title.equals(sample.title)).findFirst().orElse(null);
            if (course == null) {
                course = service.create(teacher, sample.title, sample.description);
                if (i < samples.length - 1) service.publish(teacher, course.id);
            }
            Long id = course.id;
            List<Lesson> existing = lessons.findByCourseIdOrderById(id);
            for (Material lesson : sample.lessons) {
                if (existing.stream().noneMatch(l -> lesson.title.equals(l.title)))
                    service.addLesson(teacher, id, lesson.title, lesson.body);
            }
            for (Task task : sample.tasks) {
                if (tasks.findByCourseIdOrderById(id).stream().noneMatch(a -> task.title.equals(a.title)))
                    service.addAssignment(teacher, id, task.title, task.body);
            }
            if (!course.published) continue;
            List<Account> enrolled = new ArrayList<>(group.subList(0, 5 - i % 4));
            if (i % 2 == 0) enrolled.add(main);
            for (Account a : enrolled) service.enroll(a, id);
            List<Assignment> entries = tasks.findByCourseIdOrderById(id);
            for (int j = 0; j < sample.tasks.size(); j++) {
                Task task = sample.tasks.get(j);
                Assignment assignment = entries.stream().filter(a -> a.title.equals(task.title)).findFirst().orElseThrow();
                Account author = i % 2 == 0 && j == 0 ? main : group.get(j % enrolled.size());
                if (works.existsByAssignmentIdAndStudentId(assignment.id, author.id)) continue;
                service.submit(author, assignment.id, task.answer);
                if (task.feedback != null) {
                    Submission answer = works.findByAssignmentIdAndStudentId(assignment.id, author.id).getFirst();
                    service.grade(teacher, answer.id, 100, task.feedback);
                }
            }
        }
    }
}
