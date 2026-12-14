package ru.mirea.lms;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public String email;
    public String name;
    public String passwordHash;
    public String role;

    public boolean isTeacher() {
        return "TEACHER".equals(role);
    }
}
