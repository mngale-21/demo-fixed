package com.amatuer3.demo.model;

/** Result totals for one student over a selected exam/class scope. */
public class ResultStudentSummary {
    private final String username;
    private final String studentName;
    private final String className;
    private final long total;
    private final double average;
    private final long passed;
    private final double passPercentage;
    private final String overallGrade;
    private final boolean low;

    public ResultStudentSummary(String username, String studentName, String className,
                                long total, double average, long passed,
                                double passPercentage, String overallGrade, boolean low) {
        this.username = username;
        this.studentName = studentName;
        this.className = className;
        this.total = total;
        this.average = average;
        this.passed = passed;
        this.passPercentage = passPercentage;
        this.overallGrade = overallGrade;
        this.low = low;
    }

    public String getUsername() { return username; }
    public String getStudentName() { return studentName; }
    public String getClassName() { return className; }
    public long getTotal() { return total; }
    public double getAverage() { return average; }
    public long getPassed() { return passed; }
    public double getPassPercentage() { return passPercentage; }
    public String getOverallGrade() { return overallGrade; }
    public boolean isLow() { return low; }
}
