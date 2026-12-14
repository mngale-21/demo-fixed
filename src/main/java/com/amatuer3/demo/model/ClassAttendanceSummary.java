package com.amatuer3.demo.model;

/** Attendance overview for one class. */
public class ClassAttendanceSummary {
    private final String className;
    private final long total;
    private final long present;
    private final double percentage;

    public ClassAttendanceSummary(String className, long total, long present, double percentage) {
        this.className = className;
        this.total = total;
        this.present = present;
        this.percentage = percentage;
    }

    public String getClassName() { return className; }
    public long getTotal() { return total; }
    public long getPresent() { return present; }
    public double getPercentage() { return percentage; }
}
