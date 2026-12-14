package com.amatuer3.demo.model;

import java.util.List;

/** Read-only dashboard summary for one class/stream. */
public class ClassSummary {
    private final String name;
    private final String level;
    private final String stream;
    private final String combination;
    private final String teacherName;
    private final int studentCount;
    private final List<Subject> subjects;

    public ClassSummary(String name, String level, String stream, String combination,
                        String teacherName, int studentCount, List<Subject> subjects) {
        this.name = name;
        this.level = level;
        this.stream = stream;
        this.combination = combination;
        this.teacherName = teacherName;
        this.studentCount = studentCount;
        this.subjects = subjects == null ? List.of() : List.copyOf(subjects);
    }

    public String getName() { return name; }
    public String getLevel() { return level; }
    public String getStream() { return stream; }
    public String getCombination() { return combination; }
    public String getTeacherName() { return teacherName; }
    public int getStudentCount() { return studentCount; }
    public List<Subject> getSubjects() { return subjects; }
}
