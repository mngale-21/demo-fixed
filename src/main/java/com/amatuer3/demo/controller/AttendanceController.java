package com.amatuer3.demo.controller;

import com.amatuer3.demo.model.Attendance;
import com.amatuer3.demo.model.User;
import com.amatuer3.demo.model.SchoolClass;
import com.amatuer3.demo.Repository.AttendanceRepository;
import com.amatuer3.demo.Repository.UserRepository;
import com.amatuer3.demo.Repository.SchoolClassRepository;
import jakarta.servlet.http.HttpSession;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@Controller
public class AttendanceController {

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SchoolClassRepository schoolClassRepository;

    /**
     * 1. OPEN ADMIN ATTENDANCE PAGE
     * Inafungua Admin_attendance.html
     */
    @GetMapping("/admin/attendance_dashboard")
    public String showAttendanceDashboard(HttpSession session, Model model) {
        User user = (User) session.getAttribute("loggedInUser");
        
        // Ulinzi wa Role
        if (user == null || !"ADMIN".equalsIgnoreCase(user.getRole())) {
            return "redirect:/"; 
        }

        LocalDate today = LocalDate.now();
        List<Attendance> todaysLogs = attendanceRepository.findAll().stream()
                .filter(a -> school(user).equals(school(a.getSchoolCode()))
                        && a.getAttendanceDate() != null && a.getAttendanceDate().equals(today))
                .toList();

        model.addAttribute("currentUser", user); // Muhimu kwa Navbar
        model.addAttribute("recentAttendance", todaysLogs);
        
        return "Admin_attendance"; 
    }

    /**
     * 2. UPLOAD EXCEL LOGIC (ADMIN ONLY)
     */
    @PostMapping("/admin/upload_attendance")
    public String uploadAttendance(@RequestParam("file") MultipartFile file, HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        if (file.isEmpty()) {
            return "redirect:/admin/attendance_dashboard?error=no_file";
        }

        try (InputStream is = file.getInputStream();
             Workbook workbook = new XSSFWorkbook(is)) {
            
            Sheet sheet = workbook.getSheetAt(0);
            List<Attendance> list = new ArrayList<>();
            LocalDate today = LocalDate.now();

            for (Row row : sheet) {
                if (row.getRowNum() == 0) continue; 

                if (row.getCell(0) == null || row.getCell(0).getCellType() == CellType.BLANK) continue;

                DataFormatter formatter = new DataFormatter();
                String regId = formatter.formatCellValue(row.getCell(0)).trim();
                String status = formatter.formatCellValue(row.getCell(1)).trim().toUpperCase();
                User student = userRepository.findByUsername(regId).orElse(null);
                if (student == null || !"STUDENT".equalsIgnoreCase(student.getRole()) || !school(admin).equals(school(student))
                        || !("PRESENT".equals(status) || "ABSENT".equals(status) || "PERMISSION".equals(status))) continue;

                List<Attendance> existing = attendanceRepository.findByUsernameAndAttendanceDate(regId, today);
                
                if (existing.isEmpty()) {
                    Attendance att = new Attendance();
                    att.setUsername(regId);
                    att.setAttendanceDate(today);
                    att.setStatus(status); att.setSchoolCode(school(admin)); att.setClassName(student.getClassName());
                    att.setRecordedBy(admin.getUsername());
                    list.add(att);
                }
            }
            
            if (!list.isEmpty()) {
                attendanceRepository.saveAll(list);
            }
            
        } catch (Exception e) {
            e.printStackTrace();
            return "redirect:/admin/attendance_dashboard?error=fail";
        }
        
        return "redirect:/admin/attendance_dashboard?attendance_success";
    }

    /**
     * 3. STUDENT VIEW (Zilizorekebishwa)
     * URL hii "/student/attendance" sasa inalingana na Sidebar yako
     */
    @GetMapping("/student/attendance")
    public String viewMyAttendance(HttpSession session, Model model) {
        // 1. Pata user kutoka session
        User user = (User) session.getAttribute("loggedInUser");
        
        // 2. Kagua usalama
        if (user == null || !"STUDENT".equalsIgnoreCase(user.getRole())) {
            return "redirect:/";
        }

        // 3. Vuta data za huyu mwanafunzi pekee kwa kutumia username yake
        List<Attendance> myAtt = attendanceRepository.findBySchoolCodeAndUsernameOrderByAttendanceDateDesc(school(user), user.getUsername());
        
        // 4. Piga mahesabu ya asilimia na Trend (Hii ni sehemu ya ripoti yako)
        long presentCount = myAtt.stream().filter(a -> "PRESENT".equalsIgnoreCase(a.getStatus())).count();
        long absentCount = myAtt.stream().filter(a -> "ABSENT".equalsIgnoreCase(a.getStatus())).count();
        double total = myAtt.size();
        double percentage = (total > 0) ? ((double) presentCount / total) * 100 : 0;

        // 5. Tuma kila kitu kwenye HTML
        model.addAttribute("currentUser", user); // Lazima ili jina lionekane kwenye Navbar
        model.addAttribute("attendanceList", myAtt);
        model.addAttribute("presentDays", presentCount);
        model.addAttribute("absentDays", absentCount);
        model.addAttribute("percent", String.format("%.1f", percentage));

        return "Student_attendance"; 
    }

    @GetMapping("/teacher/attendance")
    public String teacherAttendance(HttpSession session, Model model) {
        User teacher = teacher(session);
        if (teacher == null) return "redirect:/";
        String school = school(teacher);
        SchoolClass clazz = assignedClass(teacher, school);
        List<User> students = clazz == null ? List.of() : userRepository.findBySchoolCodeAndClassNameAndRoleOrderByFirstNameAsc(school, clazz.getName(), "STUDENT");
        Map<String, String> statuses = new HashMap<>();
        if (clazz != null) attendanceRepository.findBySchoolCodeAndClassNameAndAttendanceDateOrderByUsernameAsc(school, clazz.getName(), LocalDate.now()).forEach(a -> statuses.put(a.getUsername(), a.getStatus()));
        model.addAttribute("currentUser", teacher); model.addAttribute("teacherClass", clazz); model.addAttribute("students", students);
        model.addAttribute("statusByUsername", statuses); model.addAttribute("today", LocalDate.now());
        return "teacher_attendance";
    }

    @PostMapping("/teacher/attendance")
    public String saveTeacherAttendance(@RequestParam Map<String, String> params, HttpSession session) {
        User teacher = teacher(session);
        if (teacher == null) return "redirect:/";
        String school = school(teacher);
        SchoolClass clazz = assignedClass(teacher, school);
        if (clazz == null) return "redirect:/teacher/attendance?error=no_class";
        LocalDate date = LocalDate.now();
        List<User> students = userRepository.findBySchoolCodeAndClassNameAndRoleOrderByFirstNameAsc(school, clazz.getName(), "STUDENT");
        List<Attendance> records = attendanceRepository.findBySchoolCodeAndClassNameAndAttendanceDateOrderByUsernameAsc(school, clazz.getName(), date);
        Map<String, Attendance> existing = new HashMap<>(); records.forEach(a -> existing.put(a.getUsername(), a));
        List<Attendance> toSave = new ArrayList<>();
        for (User student : students) {
            String status = params.get("status_" + student.getUsername());
            if (!("PRESENT".equals(status) || "ABSENT".equals(status) || "PERMISSION".equals(status))) continue;
            Attendance attendance = existing.getOrDefault(student.getUsername(), new Attendance());
            attendance.setUsername(student.getUsername()); attendance.setClassName(clazz.getName()); attendance.setSchoolCode(school);
            attendance.setAttendanceDate(date); attendance.setStatus(status); attendance.setRecordedBy(teacher.getUsername());
            toSave.add(attendance);
        }
        if (!toSave.isEmpty()) attendanceRepository.saveAll(toSave);
        return "redirect:/teacher/attendance?saved=today";
    }

    private User admin(HttpSession session) { User user = (User) session.getAttribute("loggedInUser"); return user != null && "ADMIN".equalsIgnoreCase(user.getRole()) ? user : null; }
    private User teacher(HttpSession session) { User user = (User) session.getAttribute("loggedInUser"); return user != null && "TEACHER".equalsIgnoreCase(user.getRole()) ? user : null; }
    private String school(User user) { return user.getSchoolCode() == null || user.getSchoolCode().isBlank() ? "DEFAULT" : user.getSchoolCode(); }
    private String school(String code) { return code == null || code.isBlank() ? "DEFAULT" : code; }
    private SchoolClass assignedClass(User teacher, String school) {
        if (teacher.getClassName() != null && !teacher.getClassName().isBlank()) {
            SchoolClass direct = schoolClassRepository.findBySchoolCodeAndName(school, teacher.getClassName().trim()).orElse(null);
            if (direct != null) return direct;
        }
        return schoolClassRepository.findBySchoolCodeAndTeacherUsernameAndActiveTrue(school, teacher.getUsername()).orElse(null);
    }
}
