package ru.mirea.lms;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@Transactional
class LearningService {
    private final Courses courses;
    private final Enrollments enrollments;
    private final Lessons lessons;
    private final Assignments assignments;
    private final Submissions submissions;

    LearningService(Courses courses, Enrollments enrollments, Lessons lessons,
                    Assignments assignments, Submissions submissions) {
        this.courses = courses;
        this.enrollments = enrollments;
        this.lessons = lessons;
        this.assignments = assignments;
        this.submissions = submissions;
    }

    static String required(String value, int limit) {
        if (value == null || value.isBlank() || value.length() > limit)
            throw new ResponseStatusException(BAD_REQUEST);
        return value.strip();
    }

    static void allow(boolean permitted) {
        if (!permitted) throw new ResponseStatusException(FORBIDDEN);
    }

    static <T> T get(Optional<T> result) {
        return result.orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    }

    Course create(Account teacher, String title, String description) {
        allow(teacher.isTeacher());
        Course course = new Course();
        course.teacherId = teacher.id;
        update(course, title, description);
        return courses.save(course);
    }

    private void update(Course course, String title, String description) {
        course.title = required(title, 120);
        course.description = required(description, 1500);
    }

    Course owned(Account account, Long id) {
        Course course = get(courses.findById(id));
        allow(account.isTeacher() && course.teacherId.equals(account.id));
        return course;
    }

    void edit(Account teacher, Long id, String title, String description) {
        update(owned(teacher, id), title, description);
    }

    void publish(Account teacher, Long id) {
        owned(teacher, id).published = true;
    }

    void enroll(Account student, Long id) {
        Course course = get(courses.findById(id));
        allow(!student.isTeacher() && course.published);
        if (enrollments.existsByCourseIdAndStudentId(id, student.id)) return;
        Enrollment enrollment = new Enrollment();
        enrollment.studentId = student.id;
        enrollment.courseId = id;
        enrollments.save(enrollment);
    }

    Course accessible(Account user, Long id) {
        if (user.isTeacher()) return owned(user, id);
        Course course = get(courses.findById(id));
        allow(course.published && enrollments.existsByCourseIdAndStudentId(id, user.id));
        return course;
    }

    void addLesson(Account teacher, Long id, String title, String body) {
        Lesson lesson = new Lesson();
        lesson.courseId = owned(teacher, id).id;
        lesson.title = required(title, 120);
        lesson.body = required(body, 10000);
        lessons.save(lesson);
    }

    void addAssignment(Account teacher, Long id, String title, String body) {
        Assignment task = new Assignment();
        task.courseId = owned(teacher, id).id;
        task.title = required(title, 120);
        task.body = required(body, 10000);
        assignments.save(task);
    }

    void submit(Account student, Long taskId, String answer) {
        allow(!student.isTeacher());
        Assignment task = get(assignments.findById(taskId));
        accessible(student, task.courseId);
        if (submissions.existsByAssignmentIdAndStudentId(taskId, student.id))
            throw new ResponseStatusException(CONFLICT);
        Submission work = new Submission();
        work.assignmentId = taskId;
        work.studentId = student.id;
        work.answer = required(answer, 10000);
        submissions.save(work);
    }

    Long grade(Account teacher, Long id, int grade, String feedback) {
        Submission work = get(submissions.findById(id));
        Assignment task = get(assignments.findById(work.assignmentId));
        owned(teacher, task.courseId);
        if (grade < 0 || grade > 100) throw new ResponseStatusException(BAD_REQUEST);
        work.grade = grade;
        work.feedback = required(feedback, 2000);
        return task.id;
    }
}
