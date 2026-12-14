package com.amatuer3.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "results")
public class Result {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;    // Registration Number ya mwanafunzi
    private String courseName;  // Jina la somo
    private int marks;          // Alama alizopata
    private String grade;       // A, B, C, D, au F
    private String examType;    // Mfano: "Terminal", "Annual", "Mock"

    @Column(name = "subject_code", length = 30)
    private String subjectCode;

    @Column(name = "class_name", length = 80)
    private String className;

    @Column(name = "teacher_username", length = 120)
    private String teacherUsername;

    @Column(name = "school_code", length = 80)
    private String schoolCode = "DEFAULT";

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // --- CONSTRUCTORS ---
    public Result() {}

    // --- GETTERS AND SETTERS ---
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getCourseName() { return courseName; }
    public void setCourseName(String courseName) { this.courseName = courseName; }

    public int getMarks() { return marks; }
    public void setMarks(int marks) { this.marks = marks; }

    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }

    public String getExamType() { return examType; }
    public void setExamType(String examType) { this.examType = examType; }

    public String getSubjectCode() { return subjectCode; }
    public void setSubjectCode(String subjectCode) { this.subjectCode = subjectCode; }
    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }
    public String getTeacherUsername() { return teacherUsername; }
    public void setTeacherUsername(String teacherUsername) { this.teacherUsername = teacherUsername; }
    public String getSchoolCode() { return schoolCode; }
    public void setSchoolCode(String schoolCode) { this.schoolCode = schoolCode; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
