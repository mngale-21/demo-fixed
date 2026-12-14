package com.amatuer3.demo.model;

/** Attendance totals for one student over a selected period. */
public class AttendanceStudentSummary {
    private final String username;
    private final String studentName;
    private final String className;
    private final long total;
    private final long present;
    private final long absent;
    private final long permission;
    private final double percentage;
    private final boolean low;

    public AttendanceStudentSummary(String username, String studentName, String className,
                                    long total, long present, long absent, long permission,
                                    double percentage, boolean low) {
        this.username = username;
        this.studentName = studentName;
        this.className = className;
        this.total = total;
        this.present = present;
        this.absent = absent;
        this.permission = permission;
        this.percentage = percentage;
        this.low = low;
    }

    public String getUsername() { return username; }
    public String getStudentName() { return studentName; }
    public String getClassName() { return className; }
    public long getTotal() { return total; }
    public long getPresent() { return present; }
    public long getAbsent() { return absent; }
    public long getPermission() { return permission; }
    public double getPercentage() { return percentage; }
    public boolean isLow() { return low; }
}
