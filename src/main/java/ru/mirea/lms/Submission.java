package ru.mirea.lms;

import jakarta.persistence.*;

@Entity
@Table(name = "submissions")
public class Submission {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public Long assignmentId;
    public Long studentId;
    public String answer;
    public String feedback;
    public Integer grade;

}
