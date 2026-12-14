package com.amatuer3.demo.model;

import java.time.LocalDate;

/** A read-only attendance row used by admin/teacher reports. */
public class AttendanceReportRow {
    private final String username;
    private final String studentName;
    private final String className;
    private final LocalDate date;
    private final String status;

    public AttendanceReportRow(String username, String studentName, String className,
                               LocalDate date, String status) {
        this.username = username;
        this.studentName = studentName;
        this.className = className;
        this.date = date;
        this.status = status;
    }

    public String getUsername() { return username; }
    public String getStudentName() { return studentName; }
    public String getClassName() { return className; }
    public LocalDate getDate() { return date; }
    public String getStatus() { return status; }
}
