package com.amatuer3.demo.model;

/** Results overview for one class. */
public class ClassResultSummary {
    private final String className;
    private final int studentCount;
    private final long resultCount;
    private final long studentsWithResults;
    private final long passedStudents;
    private final double passPercentage;
    private final double averageMarks;
    private final long gradeA;
    private final long gradeB;
    private final long gradeC;
    private final long gradeD;
    private final long gradeF;

    public ClassResultSummary(String className, int studentCount, long resultCount,
                              long studentsWithResults, long passedStudents,
                              double passPercentage, double averageMarks,
                              long gradeA, long gradeB, long gradeC, long gradeD, long gradeF) {
        this.className = className;
        this.studentCount = studentCount;
        this.resultCount = resultCount;
        this.studentsWithResults = studentsWithResults;
        this.passedStudents = passedStudents;
        this.passPercentage = passPercentage;
        this.averageMarks = averageMarks;
        this.gradeA = gradeA;
        this.gradeB = gradeB;
        this.gradeC = gradeC;
        this.gradeD = gradeD;
        this.gradeF = gradeF;
    }

    public String getClassName() { return className; }
    public int getStudentCount() { return studentCount; }
    public long getResultCount() { return resultCount; }
    public long getStudentsWithResults() { return studentsWithResults; }
    public long getPassedStudents() { return passedStudents; }
    public double getPassPercentage() { return passPercentage; }
    public double getAverageMarks() { return averageMarks; }
    public long getGradeA() { return gradeA; }
    public long getGradeB() { return gradeB; }
    public long getGradeC() { return gradeC; }
    public long getGradeD() { return gradeD; }
    public long getGradeF() { return gradeF; }
}
