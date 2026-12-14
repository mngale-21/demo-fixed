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
    private final long resultCount;
    private final double passPercentage;
    private final double averageMarks;
    private final long gradeA;
    private final long gradeB;
    private final long gradeC;
    private final long gradeD;
    private final long gradeF;
    private final double attendancePercentage;

    public ClassSummary(String name, String level, String stream, String combination,
                        String teacherName, int studentCount, List<Subject> subjects) {
        this(name, level, stream, combination, teacherName, studentCount, subjects,
                0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public ClassSummary(String name, String level, String stream, String combination,
                        String teacherName, int studentCount, List<Subject> subjects,
                        long resultCount, double passPercentage, double averageMarks,
                        long gradeA, long gradeB, long gradeC, long gradeD, long gradeF,
                        double attendancePercentage) {
        this.name = name;
        this.level = level;
        this.stream = stream;
        this.combination = combination;
        this.teacherName = teacherName;
        this.studentCount = studentCount;
        this.subjects = subjects == null ? List.of() : List.copyOf(subjects);
        this.resultCount = resultCount;
        this.passPercentage = passPercentage;
        this.averageMarks = averageMarks;
        this.gradeA = gradeA;
        this.gradeB = gradeB;
        this.gradeC = gradeC;
        this.gradeD = gradeD;
        this.gradeF = gradeF;
        this.attendancePercentage = attendancePercentage;
    }

    public String getName() { return name; }
    public String getLevel() { return level; }
    public String getStream() { return stream; }
    public String getCombination() { return combination; }
    public String getTeacherName() { return teacherName; }
    public int getStudentCount() { return studentCount; }
    public List<Subject> getSubjects() { return subjects; }
    public long getResultCount() { return resultCount; }
    public double getPassPercentage() { return passPercentage; }
    public double getAverageMarks() { return averageMarks; }
    public long getGradeA() { return gradeA; }
    public long getGradeB() { return gradeB; }
    public long getGradeC() { return gradeC; }
    public long getGradeD() { return gradeD; }
    public long getGradeF() { return gradeF; }
    public double getAttendancePercentage() { return attendancePercentage; }
}
