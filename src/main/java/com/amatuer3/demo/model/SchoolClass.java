package com.amatuer3.demo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "school_classes", uniqueConstraints = @UniqueConstraint(columnNames = {"school_code", "name"}))
public class SchoolClass {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 80) private String name;
    @Column(length = 40) private String level;
    @Column(length = 40) private String stream;
    @Column(length = 80) private String combination;
    @Column(name = "teacher_username", length = 120) private String teacherUsername;
    @Column(name = "academic_year", length = 20) private String academicYear;
    @Column(name = "school_code", nullable = false, length = 80) private String schoolCode = "DEFAULT";
    @Column(nullable = false) private boolean active = true;
    @Column(name = "created_at", updatable = false) private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getStream() { return stream; }
    public void setStream(String stream) { this.stream = stream; }
    public String getCombination() { return combination; }
    public void setCombination(String combination) { this.combination = combination; }
    public String getTeacherUsername() { return teacherUsername; }
    public void setTeacherUsername(String teacherUsername) { this.teacherUsername = teacherUsername; }
    public String getAcademicYear() { return academicYear; }
    public void setAcademicYear(String academicYear) { this.academicYear = academicYear; }
    public String getSchoolCode() { return schoolCode; }
    public void setSchoolCode(String schoolCode) { this.schoolCode = schoolCode; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
