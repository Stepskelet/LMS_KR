package ru.mirea.lms;

import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface Accounts extends JpaRepository<Account, Long> {
    Optional<Account> findByEmail(String email);
}

interface Courses extends JpaRepository<Course, Long> {
    @Query(value = """
        select c.id,
            (select count(*) from lessons where course_id=c.id) as lessons,
            (select count(*) from assignments where course_id=c.id) as tasks,
            (select count(*) from enrollments where course_id=c.id) as students
        from courses c where c.id in :ids
        """, nativeQuery = true)
    List<CourseStats> stats(List<Long> ids);

    List<Course> findByPublishedTrueOrderByIdDesc();
    List<Course> findByTeacherIdOrderByIdDesc(Long teacherId);
}

interface Enrollments extends JpaRepository<Enrollment, Long> {
    boolean existsByCourseIdAndStudentId(Long courseId, Long studentId);
    List<Enrollment> findByStudentId(Long studentId);
}

interface CourseStats {
    Long getId();
    int getLessons();
    int getTasks();
    int getStudents();
}

interface TaskStatus {
    Long getId();
    Long getCourse();
    String getTitle();
    String getSubject();
    int getPending();
    Integer getGrade();
}

interface Lessons extends JpaRepository<Lesson, Long> {
    List<Lesson> findByCourseIdOrderById(Long courseId);
}

interface Assignments extends JpaRepository<Assignment, Long> {
    @Query(value = """
        select a.id, c.id as course, a.title, c.title as subject,
            count(case when s.grade is null then s.id end) as pending, max(s.grade) as grade
        from assignments a join courses c on c.id=a.course_id
        left join submissions s on s.assignment_id=a.id and (:teacher=true or s.student_id=:uid)
        where (:teacher=true and c.teacher_id=:uid)
           or (:teacher=false and c.published=true and exists
               (select 1 from enrollments e where e.course_id=c.id and e.student_id=:uid))
        group by a.id, c.id, a.title, c.title order by a.id desc
        """, nativeQuery = true)
    List<TaskStatus> dashboard(Long uid, boolean teacher);

    List<Assignment> findByCourseIdOrderById(Long courseId);
}

interface Submissions extends JpaRepository<Submission, Long> {
    boolean existsByAssignmentIdAndStudentId(Long assignmentId, Long studentId);
    List<Submission> findByAssignmentIdOrderByIdDesc(Long assignmentId);
    List<Submission> findByAssignmentIdAndStudentId(Long assignmentId, Long studentId);
}
