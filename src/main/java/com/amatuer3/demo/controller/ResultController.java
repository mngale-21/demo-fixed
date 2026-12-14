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
import jakarta.servlet.http.HttpSession;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
    if (user == null || !("ADMIN".equalsIgnoreCase(user.getRole()) || "TEACHER".equalsIgnoreCase(user.getRole()))) {
        return "redirect:/";
    }
    String school = school(user);
    List<SchoolClass> classes;
    if ("TEACHER".equalsIgnoreCase(user.getRole())) {
        SchoolClass assigned = assignedClass(user, school);
        classes = assigned == null ? List.of() : List.of(assigned);
        model.addAttribute("subjects", assignedSubjects(assigned, school));
    } else {
        classes = schoolClassRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school);
        model.addAttribute("subjects", subjectRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school));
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
        if (uploader == null || !("ADMIN".equalsIgnoreCase(uploader.getRole()) || "TEACHER".equalsIgnoreCase(uploader.getRole()))) {
            return "redirect:/";
        }
        if (file.isEmpty()) return "redirect:/admin/upload_results?error";

        String school = school(uploader);
        SchoolClass assignedClass = "TEACHER".equalsIgnoreCase(uploader.getRole()) ? assignedClass(uploader, school) : null;
        if ("TEACHER".equalsIgnoreCase(uploader.getRole()) && assignedClass == null) {
            return "redirect:/admin/upload_results?error=no_class";
        }
        String selectedClass = className == null ? "" : className.trim();
        if (assignedClass != null) selectedClass = assignedClass.getName();
        if (selectedClass.isBlank() && "ADMIN".equalsIgnoreCase(uploader.getRole())) {
            return "redirect:/admin/upload_results?error=no_class";
        }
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
            return "redirect:/" + ("TEACHER".equalsIgnoreCase(uploader.getRole()) ? "teacher_dashboard" : "admin_dashboard") + "?success=results";
            
        } catch (Exception e) { 
            e.printStackTrace();
            return "redirect:/admin/upload_results?error_processing"; 
        }
    }

    private String school(User user) { return user.getSchoolCode() == null || user.getSchoolCode().isBlank() ? "DEFAULT" : user.getSchoolCode(); }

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
