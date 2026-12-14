package com.amatuer3.demo.controller;

import com.amatuer3.demo.model.Result;
import com.amatuer3.demo.model.SchoolClass;
import com.amatuer3.demo.model.Subject;
import com.amatuer3.demo.model.User;
import com.amatuer3.demo.Repository.ResultRepository;
import com.amatuer3.demo.Repository.SchoolClassRepository;
import com.amatuer3.demo.Repository.SubjectRepository;
import com.amatuer3.demo.Repository.UserRepository;
import com.amatuer3.demo.Repository.ClassSubjectRepository;
import com.amatuer3.demo.model.ClassResultSummary;
import com.amatuer3.demo.model.ResultReportRow;
import com.amatuer3.demo.model.ResultStudentSummary;
import com.amatuer3.demo.service.PdfReportService;
import jakarta.servlet.http.HttpSession;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.Comparator;
import java.util.stream.Collectors;

@Controller
public class ResultController {

    @Autowired
    private ResultRepository resultRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private SchoolClassRepository schoolClassRepository;
    @Autowired
    private SubjectRepository subjectRepository;
    @Autowired
    private ClassSubjectRepository classSubjectRepository;
    @Autowired
    private PdfReportService pdfReportService;

    // ==========================================
    // 1. STUDENT: VIEW RESULTS
    // ==========================================
    @GetMapping("/student/results")
    public String viewMyResults(HttpSession session, 
                                @RequestParam(value = "examType", required = false) String examType,
                                Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        if (user == null || !"STUDENT".equalsIgnoreCase(user.getRole())) {
            return "redirect:/";
        }

        List<Result> myResults = (examType != null && !examType.isEmpty()) 
            ? resultRepository.findByUsernameAndExamType(user.getUsername(), examType) 
            : Collections.emptyList();

        int total = 0;
        List<Integer> pointsList = new ArrayList<>();
        for (Result r : myResults) {
            total += r.getMarks();
            pointsList.add(getGradePoints(r.getGrade()));
        }

        double avg = (myResults.size() > 0) ? (double) total / myResults.size() : 0.0;
        int totalPoints = calculateBest7(pointsList);

        model.addAttribute("currentUser", user); 
        model.addAttribute("results", myResults); 
        model.addAttribute("totalMarks", total);
        model.addAttribute("average", avg);
        model.addAttribute("totalPoints", totalPoints);
        model.addAttribute("division", getDivisionName(totalPoints, pointsList.size()));
        model.addAttribute("selectedExam", examType); 
        
        return "StudentResult"; 
    }

    // ==========================================
    // 2. ADMIN: SHOW UPLOAD PAGE (GET)
    // ==========================================
    @GetMapping("/admin/upload_results")
public String showUploadPage(HttpSession session, Model model) {
    User user = (User) session.getAttribute("loggedInUser");
    if (user == null || !"TEACHER".equalsIgnoreCase(user.getRole())) {
        return user != null && "ADMIN".equalsIgnoreCase(user.getRole()) ? "redirect:/admin/results_dashboard" : "redirect:/";
    }
    String school = school(user);
    List<SchoolClass> classes;
    if ("TEACHER".equalsIgnoreCase(user.getRole())) {
        SchoolClass assigned = assignedClass(user, school);
        classes = assigned == null ? List.of() : List.of(assigned);
        model.addAttribute("subjects", assignedSubjects(assigned, school));
    } else {
        classes = List.of();
    }
    model.addAttribute("classes", classes);
    model.addAttribute("currentUser", user);
    return "upload_results"; 
}

    // ==========================================
    // 3. ADMIN: PROCESS EXCEL UPLOAD (POST)
    // ==========================================
    @PostMapping("/admin/perform_upload")
    public String uploadExcel(@RequestParam("file") MultipartFile file, 
                              @RequestParam("examType") String examType,
                              @RequestParam(value = "subjectCode", required = false, defaultValue = "") String subjectCode,
                              @RequestParam(value = "className", required = false, defaultValue = "") String className,
                              HttpSession session) {
        User uploader = (User) session.getAttribute("loggedInUser");
        if (uploader == null || !"TEACHER".equalsIgnoreCase(uploader.getRole())) {
            return uploader != null && "ADMIN".equalsIgnoreCase(uploader.getRole()) ? "redirect:/admin/results_dashboard" : "redirect:/";
        }
        if (file.isEmpty()) return "redirect:/admin/upload_results?error";

        String school = school(uploader);
        SchoolClass assignedClass = assignedClass(uploader, school);
        if (assignedClass == null) {
            return "redirect:/admin/upload_results?error=no_class";
        }
        String selectedClass = className == null ? "" : className.trim();
        if (assignedClass != null) selectedClass = assignedClass.getName();
        if (!selectedClass.isBlank() && schoolClassRepository.findBySchoolCodeAndName(school, selectedClass).isEmpty()) {
            return "redirect:/admin/upload_results?error=invalid_class";
        }

        try (InputStream is = file.getInputStream(); Workbook workbook = new XSSFWorkbook(is)) {
            Sheet sheet = workbook.getSheetAt(0);
            List<Result> resultsList = new ArrayList<>();
            DataFormatter formatter = new DataFormatter();
            
            for (Row row : sheet) {
                if (row.getRowNum() == 0) continue; // Skip header row
                
                try {
                    Result r = new Result();
                    // Column 0: Username | Column 1: Subject code/name | Column 2: Marks
                    String username = formatter.formatCellValue(row.getCell(0)).trim();
                    String subjectCell = formatter.formatCellValue(row.getCell(1)).trim();
                    String marksCell = formatter.formatCellValue(row.getCell(2)).trim();
                    User student = userRepository.findByUsername(username).orElse(null);
                    if (student == null || !"STUDENT".equalsIgnoreCase(student.getRole()) || !school.equals(school(student))) continue;
                    String studentClass = student.getClassName() == null ? "" : student.getClassName().trim();
                    if (selectedClass.isBlank() || studentClass.equalsIgnoreCase(selectedClass)) {
                        r.setClassName(studentClass);
                    } else {
                        continue;
                    }
                    int marks = Integer.parseInt(marksCell.replace(",", "").split("\\.")[0]);
                    if (marks < 0 || marks > 100) continue;
                    String cleanSubjectCode = subjectCode == null ? "" : subjectCode.trim().toUpperCase();
                    Subject subject = cleanSubjectCode.isBlank() ? subjectRepository.findBySchoolCodeAndCode(school, subjectCell.toUpperCase()).orElse(null)
                            : subjectRepository.findBySchoolCodeAndCode(school, cleanSubjectCode).orElse(null);
                    r.setUsername(username);
                    r.setCourseName(subject == null ? subjectCell : subject.getName());
                    r.setMarks(marks);
                    r.setExamType(examType.trim().toUpperCase());
                    r.setSubjectCode(subject == null ? cleanSubjectCode : subject.getCode());
                    r.setTeacherUsername(uploader.getUsername());
                    r.setSchoolCode(school);
                    
                    calculateAndSetGrade(r);
                    resultsList.add(r);
                } catch (Exception e) { 
                    // Skip rows zenye makosa madogo madogo
                    continue; 
                }
            }
            resultRepository.saveAll(resultsList);
            return "redirect:/teacher_dashboard?success=results";
            
        } catch (Exception e) { 
            e.printStackTrace();
            return "redirect:/admin/upload_results?error_processing"; 
        }
    }

    /** Read-only academic performance dashboard for the school administrator. */
    @GetMapping("/admin/results_dashboard")
    public String adminResultsDashboard(HttpSession session, Model model,
                                        @RequestParam(value = "className", required = false, defaultValue = "") String className,
                                        @RequestParam(value = "studentUsername", required = false, defaultValue = "") String studentUsername,
                                        @RequestParam(value = "examType", required = false, defaultValue = "") String examType,
                                        @RequestParam(value = "lowOnly", required = false, defaultValue = "false") boolean lowOnly) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        List<SchoolClass> classes = schoolClassRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school);
        String selectedClass = trim(className);
        String selectedStudent = trim(studentUsername);
        String selectedExam = trim(examType).toUpperCase();
        List<User> students = userRepository.findBySchoolCodeAndRoleOrderByFirstNameAsc(school, "STUDENT").stream()
                .filter(student -> selectedClass.isBlank() || selectedClass.equalsIgnoreCase(student.getClassName()))
                .toList();
        List<Result> schoolResults = schoolResults(school);
        List<ClassResultSummary> classSummaries = classes.stream()
                .map(clazz -> classResultSummary(clazz, schoolResults, school))
                .toList();
        List<Result> filtered = schoolResults.stream()
                .filter(result -> selectedClass.isBlank() || selectedClass.equalsIgnoreCase(result.getClassName()))
                .filter(result -> selectedStudent.isBlank() || selectedStudent.equalsIgnoreCase(result.getUsername()))
                .filter(result -> selectedExam.isBlank() || selectedExam.equalsIgnoreCase(result.getExamType()))
                .toList();
        List<ResultStudentSummary> studentSummaries = students.stream()
                .map(student -> resultStudentSummary(student, filtered))
                .filter(summary -> !lowOnly || summary.isLow())
                .toList();
        model.addAttribute("currentUser", admin);
        model.addAttribute("classes", classes);
        model.addAttribute("students", students);
        model.addAttribute("classSummaries", classSummaries);
        model.addAttribute("studentSummaries", studentSummaries);
        model.addAttribute("resultRows", resultRows(filtered));
        model.addAttribute("selectedClass", selectedClass);
        model.addAttribute("selectedStudent", selectedStudent);
        model.addAttribute("selectedExam", selectedExam);
        model.addAttribute("lowOnly", lowOnly);
        return "Admin_results";
    }

    @GetMapping("/admin/results/report.pdf")
    public ResponseEntity<byte[]> adminResultsPdf(HttpSession session,
                                                  @RequestParam(value = "className", required = false, defaultValue = "") String className,
                                                  @RequestParam(value = "studentUsername", required = false, defaultValue = "") String studentUsername,
                                                  @RequestParam(value = "examType", required = false, defaultValue = "") String examType,
                                                  @RequestParam(value = "lowOnly", required = false, defaultValue = "false") boolean lowOnly) {
        User admin = admin(session);
        if (admin == null) return redirectPdf();
        String school = school(admin);
        String selectedClass = trim(className);
        String selectedStudent = trim(studentUsername);
        String selectedExam = trim(examType).toUpperCase();
        List<Result> filtered = schoolResults(school).stream()
                .filter(result -> selectedClass.isBlank() || selectedClass.equalsIgnoreCase(result.getClassName()))
                .filter(result -> selectedStudent.isBlank() || selectedStudent.equalsIgnoreCase(result.getUsername()))
                .filter(result -> selectedExam.isBlank() || selectedExam.equalsIgnoreCase(result.getExamType()))
                .toList();
        if (lowOnly) {
            List<Result> filteredForLow = filtered;
            Set<String> lowStudents = userRepository.findBySchoolCodeAndRoleOrderByFirstNameAsc(school, "STUDENT").stream()
                    .map(student -> resultStudentSummary(student, filteredForLow))
                    .filter(ResultStudentSummary::isLow).map(ResultStudentSummary::getUsername).collect(Collectors.toSet());
            filtered = filtered.stream().filter(result -> lowStudents.contains(result.getUsername())).toList();
        }
        List<String> lines = new ArrayList<>();
        lines.add("School: " + school + " | Class: " + (selectedClass.isBlank() ? "All" : selectedClass));
        lines.add("Student: " + (selectedStudent.isBlank() ? "All" : selectedStudent) + " | Exam: " + (selectedExam.isBlank() ? "All" : selectedExam));
        lines.add("Generated: " + java.time.LocalDateTime.now());
        lines.add("");
        lines.add("REG NO | STUDENT | CLASS | EXAM | SUBJECT | MARKS | GRADE");
        resultRows(filtered).forEach(row -> lines.add(row.getUsername() + " | " + row.getStudentName() + " | " + row.getClassName()
                + " | " + row.getExamType() + " | " + row.getSubject() + " | " + row.getMarks() + " | " + row.getGrade()));
        return pdf(pdfReportService.create("Academic results report", lines), "academic-results.pdf");
    }

    @GetMapping("/teacher/results/report.pdf")
    public ResponseEntity<byte[]> teacherResultsPdf(HttpSession session,
                                                    @RequestParam(value = "studentUsername", required = false, defaultValue = "") String studentUsername,
                                                    @RequestParam(value = "examType", required = false, defaultValue = "") String examType) {
        User teacher = teacher(session);
        if (teacher == null) return redirectPdf();
        String school = school(teacher);
        SchoolClass clazz = assignedClass(teacher, school);
        if (clazz == null) return pdf(pdfReportService.create("Academic results report", List.of("Mwalimu hajapangiwa darasa.")), "academic-results.pdf");
        String selectedStudent = trim(studentUsername);
        String selectedExam = trim(examType).toUpperCase();
        List<Result> filtered = schoolResults(school).stream()
                .filter(result -> clazz.getName().equalsIgnoreCase(result.getClassName()))
                .filter(result -> selectedStudent.isBlank() || selectedStudent.equalsIgnoreCase(result.getUsername()))
                .filter(result -> selectedExam.isBlank() || selectedExam.equalsIgnoreCase(result.getExamType()))
                .toList();
        List<String> lines = new ArrayList<>();
        lines.add("Class: " + clazz.getName() + " | Student: " + (selectedStudent.isBlank() ? "All" : selectedStudent));
        lines.add("Exam: " + (selectedExam.isBlank() ? "All" : selectedExam) + " | Generated: " + java.time.LocalDateTime.now());
        lines.add("");
        lines.add("REG NO | STUDENT | EXAM | SUBJECT | MARKS | GRADE");
        resultRows(filtered).forEach(row -> lines.add(row.getUsername() + " | " + row.getStudentName() + " | " + row.getExamType()
                + " | " + row.getSubject() + " | " + row.getMarks() + " | " + row.getGrade()));
        return pdf(pdfReportService.create("Teacher academic report", lines), "class-results.pdf");
    }

    private List<Result> schoolResults(String school) {
        return resultRepository.findAll().stream().filter(result -> school.equals(school(result))).toList();
    }

    private ClassResultSummary classResultSummary(SchoolClass clazz, List<Result> all, String school) {
        List<Result> results = all.stream().filter(result -> clazz.getName().equalsIgnoreCase(result.getClassName())).toList();
        Map<String, List<Result>> byStudent = results.stream().collect(Collectors.groupingBy(Result::getUsername));
        long passedStudents = byStudent.values().stream().filter(items -> items.stream().mapToInt(Result::getMarks).average().orElse(0) >= 30).count();
        double passPercentage = byStudent.isEmpty() ? 0 : (passedStudents * 100.0) / byStudent.size();
        double average = results.isEmpty() ? 0 : results.stream().mapToInt(Result::getMarks).average().orElse(0);
        return new ClassResultSummary(clazz.getName(), userRepository.findBySchoolCodeAndClassNameAndRoleOrderByFirstNameAsc(school, clazz.getName(), "STUDENT").size(),
                results.size(), byStudent.size(), passedStudents, passPercentage, average,
                countGrade(results, "A"), countGrade(results, "B"), countGrade(results, "C"), countGrade(results, "D"), countGrade(results, "F"));
    }

    private ResultStudentSummary resultStudentSummary(User student, List<Result> results) {
        List<Result> mine = results.stream().filter(result -> student.getUsername().equalsIgnoreCase(result.getUsername())).toList();
        double average = mine.isEmpty() ? 0 : mine.stream().mapToInt(Result::getMarks).average().orElse(0);
        long passed = mine.stream().filter(result -> result.getMarks() >= 30).count();
        double passPercentage = mine.isEmpty() ? 0 : (passed * 100.0) / mine.size();
        return new ResultStudentSummary(student.getUsername(), displayName(student), student.getClassName(), mine.size(), average,
                passed, passPercentage, grade(average), mine.isEmpty() || average < 50);
    }

    private List<ResultReportRow> resultRows(List<Result> results) {
        Map<String, User> users = new HashMap<>();
        for (Result result : results) userRepository.findByUsername(result.getUsername()).ifPresent(user -> users.put(result.getUsername(), user));
        return results.stream().sorted(Comparator.comparing(Result::getUsername).thenComparing(Result::getExamType, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(result -> new ResultReportRow(result.getUsername(), users.containsKey(result.getUsername()) ? displayName(users.get(result.getUsername())) : result.getUsername(),
                        result.getClassName(), result.getExamType(), result.getCourseName(), result.getMarks(), result.getGrade())).toList();
    }

    private long countGrade(List<Result> results, String grade) { return results.stream().filter(result -> grade.equalsIgnoreCase(result.getGrade())).count(); }
    private String grade(double average) { return average >= 75 ? "A" : average >= 65 ? "B" : average >= 45 ? "C" : average >= 30 ? "D" : "F"; }
    private String displayName(User user) { return ((user.getFirstName() == null ? "" : user.getFirstName()) + " " + (user.getLastName() == null ? "" : user.getLastName())).trim(); }
    private String trim(String value) { return value == null ? "" : value.trim(); }
    private User admin(HttpSession session) { User user = (User) session.getAttribute("loggedInUser"); return user != null && "ADMIN".equalsIgnoreCase(user.getRole()) ? user : null; }
    private User teacher(HttpSession session) { User user = (User) session.getAttribute("loggedInUser"); return user != null && "TEACHER".equalsIgnoreCase(user.getRole()) ? user : null; }
    private ResponseEntity<byte[]> pdf(byte[] bytes, String filename) { return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"").contentType(MediaType.APPLICATION_PDF).body(bytes); }
    private ResponseEntity<byte[]> redirectPdf() { return ResponseEntity.status(302).header(HttpHeaders.LOCATION, "/").build(); }

    private String school(User user) { return user.getSchoolCode() == null || user.getSchoolCode().isBlank() ? "DEFAULT" : user.getSchoolCode(); }
    private String school(Result result) { return result.getSchoolCode() == null || result.getSchoolCode().isBlank() ? "DEFAULT" : result.getSchoolCode(); }

    private SchoolClass assignedClass(User teacher, String school) {
        if (teacher.getClassName() != null && !teacher.getClassName().isBlank()) {
            SchoolClass direct = schoolClassRepository.findBySchoolCodeAndName(school, teacher.getClassName().trim()).orElse(null);
            if (direct != null) return direct;
        }
        return schoolClassRepository.findBySchoolCodeAndTeacherUsernameAndActiveTrue(school, teacher.getUsername()).orElse(null);
    }

    private List<Subject> assignedSubjects(SchoolClass clazz, String school) {
        if (clazz == null) return List.of();
        List<String> codes = classSubjectRepository.findBySchoolCodeAndClassNameAndActiveTrueOrderBySubjectCodeAsc(school, clazz.getName())
                .stream().map(link -> link.getSubjectCode()).toList();
        if (codes.isEmpty()) return subjectRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school);
        return codes.stream().map(code -> subjectRepository.findBySchoolCodeAndCode(school, code).orElse(null))
                .filter(java.util.Objects::nonNull).toList();
    }

    // ==========================================
    // HELPER METHODS (Logic ya Tanzania O-Level)
    // ==========================================
    private void calculateAndSetGrade(Result r) {
        int m = r.getMarks();
        if (m >= 75) r.setGrade("A");
        else if (m >= 65) r.setGrade("B");
        else if (m >= 45) r.setGrade("C");
        else if (m >= 30) r.setGrade("D");
        else r.setGrade("F");
    }

    private int getGradePoints(String g) {
        if (g == null) return 5;
        switch (g.toUpperCase()) {
            case "A": return 1; 
            case "B": return 2; 
            case "C": return 3; 
            case "D": return 4; 
            default: return 5;
        }
    }

    private int calculateBest7(List<Integer> points) {
        if (points.isEmpty()) return 0;
        Collections.sort(points);
        int sum = 0;
        int limit = Math.min(points.size(), 7);
        for (int i = 0; i < limit; i++) {
            sum += points.get(i);
        }
        return sum;
    }

    private String getDivisionName(int pts, int count) {
        if (count == 0) return "No Data";
        if (count < 7) return "Incomplete (Needs 7+ subjects)";
        
        if (pts <= 17) return "Division I";
        if (pts <= 21) return "Division II";
        if (pts <= 25) return "Division III";
        if (pts <= 33) return "Division IV";
        return "Division 0";
    }
}
