package ru.mirea.lms;

import jakarta.persistence.*;

@Entity
@Table(name = "courses")
public class Course {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public Long teacherId;
    public String title;
    public String description;
    public boolean published;

    public int getCover() {
        String key = title.toLowerCase(java.util.Locale.ROOT);
        if (key.contains("алгоритм")) return 0;
        if (key.contains("java")) return 1;
        if (key.contains("docker")) return 2;
        if (key.contains("интерфейс")) return 3;
        if (key.contains("сети")) return 4;
        if (key.contains("баз данных")) return 5;
        return 6;
    }
}
