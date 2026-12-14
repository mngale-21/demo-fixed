package com.amatuer3.demo.model;

/** A read-only result row used by academic reports. */
public class ResultReportRow {
    private final String username;
    private final String studentName;
    private final String className;
    private final String examType;
    private final String subject;
    private final int marks;
    private final String grade;

    public ResultReportRow(String username, String studentName, String className,
                           String examType, String subject, int marks, String grade) {
        this.username = username;
        this.studentName = studentName;
        this.className = className;
        this.examType = examType;
        this.subject = subject;
        this.marks = marks;
        this.grade = grade;
    }

    public String getUsername() { return username; }
    public String getStudentName() { return studentName; }
    public String getClassName() { return className; }
    public String getExamType() { return examType; }
    public String getSubject() { return subject; }
    public int getMarks() { return marks; }
    public String getGrade() { return grade; }
}
