package ru.mirea.lms;

import java.security.Principal;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import static ru.mirea.lms.LearningService.*;

@Controller
class WebController {
    private final Accounts accounts;
    private final Courses courses;
    private final Enrollments enrollments;
    private final Lessons lessons;
    private final Assignments assignments;
    private final Submissions submissions;
    private final LearningService service;
    private final PasswordEncoder encoder;

    WebController(Accounts accounts, Courses courses, Enrollments enrollments, Lessons lessons,
                  Assignments assignments, Submissions submissions, LearningService service, PasswordEncoder encoder) {
        this.accounts = accounts;
        this.courses = courses;
        this.enrollments = enrollments;
        this.lessons = lessons;
        this.assignments = assignments;
        this.submissions = submissions;
        this.service = service;
        this.encoder = encoder;
    }

    @ModelAttribute("me")
    Account current(Principal principal) {
        return principal == null ? null : get(accounts.findByEmail(principal.getName()));
    }

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping("/register")
    String register() {
        return "register";
    }

    @PostMapping("/register")
    String register(@RequestParam String name, @RequestParam String email, @RequestParam String password, Model model) {
        email = email.strip().toLowerCase(Locale.ROOT);
        if (name.isBlank() || name.length() > 80 || email.length() > 200 ||
                !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || password.isBlank() ||
                password.length() < 8 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            model.addAttribute("problem", "Проверьте имя, почту и пароль (от 8 символов до 72 байт).");
            return "register";
        }
        if (accounts.findByEmail(email).isPresent()) {
            model.addAttribute("problem", "Эта почта уже зарегистрирована.");
            return "register";
        }
        Account student = new Account();
        student.name = name.strip();
        student.email = email;
        student.role = "STUDENT";
        student.passwordHash = encoder.encode(password);
        accounts.save(student);
        return "redirect:/login?created";
    }

    @GetMapping({"/", "/mine"})
    String home(@ModelAttribute("me") Account me, Model model, jakarta.servlet.http.HttpServletRequest request) {
        boolean mine = request.getServletPath().equals("/mine") || me.isTeacher();
        List<Long> joined = enrollments.findByStudentId(me.id).stream().map(e -> e.courseId).toList();
        List<Course> visible = me.isTeacher() ? courses.findByTeacherIdOrderByIdDesc(me.id)
            : courses.findByPublishedTrueOrderByIdDesc().stream().filter(c -> !mine || joined.contains(c.id)).toList();
        model.addAttribute("courses", visible);
        model.addAttribute("joined", joined);
        model.addAttribute("page", mine ? "mine" : "catalog");
        if (!visible.isEmpty()) {
            model.addAttribute("stats", courses.stats(visible.stream().map(c -> c.id).toList()).stream()
                .collect(Collectors.toMap(CourseStats::getId, x -> x)));
        }
        return "home";
    }

    @GetMapping("/tasks")
    String dashboard(@ModelAttribute("me") Account me, Model model) {
        model.addAttribute("page", "tasks");
        model.addAttribute("entries", assignments.dashboard(me.id, me.isTeacher()).stream()
            .filter(t -> !me.isTeacher() || t.getPending() > 0).toList());
        return "tasks";
    }

    @PostMapping("/teach/courses")
    String create(@ModelAttribute("me") Account me, @RequestParam String title, @RequestParam String description) {
        return "redirect:/courses/" + service.create(me, title, description).id;
    }

    @GetMapping("/courses/{id}")
    String course(@ModelAttribute("me") Account me, @PathVariable Long id, Model model) {
        model.addAttribute("course", service.accessible(me, id));
        model.addAttribute("lessons", lessons.findByCourseIdOrderById(id));
        model.addAttribute("tasks", assignments.findByCourseIdOrderById(id));
        model.addAttribute("stats", courses.stats(List.of(id)).getFirst());
        return "course";
    }

    @PostMapping("/teach/{id}/edit")
    String edit(@ModelAttribute("me") Account me, @PathVariable Long id,
                @RequestParam String title, @RequestParam String description) {
        service.edit(me, id, title, description);
        return "redirect:/courses/" + id;
    }

    @PostMapping("/teach/{id}/publish")
    String publish(@ModelAttribute("me") Account me, @PathVariable Long id) {
        service.publish(me, id);
        return "redirect:/courses/" + id;
    }

    @PostMapping("/study/{id}/enroll")
    String enroll(@ModelAttribute("me") Account me, @PathVariable Long id) {
        service.enroll(me, id);
        return "redirect:/courses/" + id;
    }

    @PostMapping("/teach/{id}/lessons")
    String lesson(@ModelAttribute("me") Account me, @PathVariable Long id,
                  @RequestParam String title, @RequestParam String body) {
        service.addLesson(me, id, title, body);
        return "redirect:/courses/" + id;
    }

    @PostMapping("/teach/{id}/assignments")
    String assignment(@ModelAttribute("me") Account me, @PathVariable Long id,
                      @RequestParam String title, @RequestParam String body) {
        service.addAssignment(me, id, title, body);
        return "redirect:/courses/" + id;
    }

    @GetMapping("/lessons/{id}")
    String lesson(@ModelAttribute("me") Account me, @PathVariable Long id, Model model) {
        Lesson lesson = get(lessons.findById(id));
        model.addAttribute("course", service.accessible(me, lesson.courseId));
        model.addAttribute("item", lesson);
        return "item";
    }

    @GetMapping("/assignments/{id}")
    String assignment(@ModelAttribute("me") Account me, @PathVariable Long id, Model model) {
        Assignment task = get(assignments.findById(id));
        model.addAttribute("course", service.accessible(me, task.courseId));
        model.addAttribute("item", task);
        List<Submission> works = me.isTeacher() ? submissions.findByAssignmentIdOrderByIdDesc(id)
                : submissions.findByAssignmentIdAndStudentId(id, me.id);
        model.addAttribute("works", works);
        model.addAttribute("names", accounts.findAllById(works.stream().map(w -> w.studentId).toList())
                .stream().collect(Collectors.toMap(a -> a.id, a -> a.name + " · " + a.email)));
        return "item";
    }

    @PostMapping("/study/{id}/submit")
    String submit(@ModelAttribute("me") Account me, @PathVariable Long id, @RequestParam String answer) {
        service.submit(me, id, answer);
        return "redirect:/assignments/" + id;
    }

    @PostMapping("/teach/submissions/{id}/grade")
    String grade(@ModelAttribute("me") Account me, @PathVariable Long id,
                 @RequestParam int grade, @RequestParam String feedback) {
        return "redirect:/assignments/" + service.grade(me, id, grade, feedback);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    String conflict(Model model) {
        model.addAttribute("status", 409);
        return "error";
    }
}
