package com.amatuer3.demo.controller;

import com.amatuer3.demo.model.Attendance;
import com.amatuer3.demo.model.User;
import com.amatuer3.demo.model.SchoolClass;
import com.amatuer3.demo.Repository.AttendanceRepository;
import com.amatuer3.demo.Repository.UserRepository;
import com.amatuer3.demo.Repository.SchoolClassRepository;
import com.amatuer3.demo.model.AttendanceReportRow;
import com.amatuer3.demo.model.AttendanceStudentSummary;
import com.amatuer3.demo.model.ClassAttendanceSummary;
import com.amatuer3.demo.service.PdfReportService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.Comparator;

@Controller
public class AttendanceController {

    @Autowired
    private AttendanceRepository attendanceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SchoolClassRepository schoolClassRepository;

    @Autowired
    private PdfReportService pdfReportService;

    /**
     * 1. OPEN ADMIN ATTENDANCE PAGE
     * Inafungua Admin_attendance.html
     */
    @GetMapping("/admin/attendance_dashboard")
    public String showAttendanceDashboard(HttpSession session, Model model,
                                          @RequestParam(value = "className", required = false, defaultValue = "") String className,
                                          @RequestParam(value = "studentUsername", required = false, defaultValue = "") String studentUsername,
                                          @RequestParam(value = "from", required = false, defaultValue = "") String from,
                                          @RequestParam(value = "to", required = false, defaultValue = "") String to,
                                          @RequestParam(value = "lowOnly", required = false, defaultValue = "false") boolean lowOnly) {
        User user = (User) session.getAttribute("loggedInUser");
        
        // Ulinzi wa Role
        if (user == null || !"ADMIN".equalsIgnoreCase(user.getRole())) {
            return "redirect:/"; 
        }

        String schoolCode = school(user);
        String selectedClass = trim(className);
        String selectedStudent = trim(studentUsername);
        LocalDate fromDate = parseDate(from);
        LocalDate toDate = parseDate(to);
        List<SchoolClass> classes = schoolClassRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(schoolCode);
        List<User> students = userRepository.findBySchoolCodeAndRoleOrderByFirstNameAsc(schoolCode, "STUDENT").stream()
                .filter(student -> selectedClass.isBlank() || selectedClass.equalsIgnoreCase(student.getClassName()))
                .toList();
        List<Attendance> schoolRecords = attendanceRepository.findAll().stream()
                .filter(record -> schoolCode.equals(school(record.getSchoolCode())) && inRange(record.getAttendanceDate(), fromDate, toDate))
                .toList();
        List<ClassAttendanceSummary> classSummaries = classes.stream().map(clazz -> classAttendanceSummary(clazz.getName(), schoolRecords)).toList();
        List<Attendance> filtered = schoolRecords.stream()
                .filter(record -> selectedClass.isBlank() || selectedClass.equalsIgnoreCase(record.getClassName()))
                .filter(record -> selectedStudent.isBlank() || selectedStudent.equalsIgnoreCase(record.getUsername()))
                .toList();
        List<AttendanceStudentSummary> studentSummaries = attendanceStudentSummaries(students, filtered);
        Set<String> lowStudents = studentSummaries.stream().filter(AttendanceStudentSummary::isLow)
                .map(AttendanceStudentSummary::getUsername).collect(java.util.stream.Collectors.toSet());
        if (lowOnly) {
            filtered = filtered.stream().filter(record -> lowStudents.contains(record.getUsername())).toList();
            studentSummaries = studentSummaries.stream().filter(AttendanceStudentSummary::isLow).toList();
        }
        model.addAttribute("currentUser", user);
        model.addAttribute("classes", classes);
        model.addAttribute("students", students);
        model.addAttribute("classSummaries", classSummaries);
        model.addAttribute("studentSummaries", studentSummaries);
        model.addAttribute("attendanceRows", attendanceRows(filtered));
        model.addAttribute("selectedClass", selectedClass);
        model.addAttribute("selectedStudent", selectedStudent);
        model.addAttribute("from", fromDate == null ? "" : fromDate.toString());
        model.addAttribute("to", toDate == null ? "" : toDate.toString());
        model.addAttribute("lowOnly", lowOnly);
        return "Admin_attendance";
    }

    /**
     * 2. UPLOAD EXCEL LOGIC (ADMIN ONLY)
     */
    @PostMapping("/admin/upload_attendance")
    public String uploadAttendance(@RequestParam("file") MultipartFile file, HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        // Attendance is entered by the class teacher. Admin is intentionally read-only.
        return "redirect:/admin/attendance_dashboard?error=read_only";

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
    public String teacherAttendance(HttpSession session, Model model,
                                    @RequestParam(value = "studentUsername", required = false, defaultValue = "") String studentUsername,
                                    @RequestParam(value = "from", required = false, defaultValue = "") String from,
                                    @RequestParam(value = "to", required = false, defaultValue = "") String to,
                                    @RequestParam(value = "lowOnly", required = false, defaultValue = "false") boolean lowOnly) {
        User teacher = teacher(session);
        if (teacher == null) return "redirect:/";
        String school = school(teacher);
        SchoolClass clazz = assignedClass(teacher, school);
        List<User> students = clazz == null ? List.of() : userRepository.findBySchoolCodeAndClassNameAndRoleOrderByFirstNameAsc(school, clazz.getName(), "STUDENT");
        Map<String, String> statuses = new HashMap<>();
        if (clazz != null) attendanceRepository.findBySchoolCodeAndClassNameAndAttendanceDateOrderByUsernameAsc(school, clazz.getName(), LocalDate.now()).forEach(a -> statuses.put(a.getUsername(), a.getStatus()));
        LocalDate fromDate = parseDate(from);
        LocalDate toDate = parseDate(to);
        List<Attendance> classRecords = clazz == null ? List.of() : attendanceRepository.findAll().stream()
                .filter(record -> school.equals(school(record.getSchoolCode())) && clazz.getName().equalsIgnoreCase(record.getClassName())
                        && inRange(record.getAttendanceDate(), fromDate, toDate))
                .toList();
        String selectedStudent = trim(studentUsername);
        List<Attendance> filtered = classRecords.stream().filter(record -> selectedStudent.isBlank() || selectedStudent.equalsIgnoreCase(record.getUsername())).toList();
        List<AttendanceStudentSummary> summaries = attendanceStudentSummaries(students, filtered);
        Set<String> lowStudents = summaries.stream().filter(AttendanceStudentSummary::isLow).map(AttendanceStudentSummary::getUsername).collect(java.util.stream.Collectors.toSet());
        if (lowOnly) {
            filtered = filtered.stream().filter(record -> lowStudents.contains(record.getUsername())).toList();
            summaries = summaries.stream().filter(AttendanceStudentSummary::isLow).toList();
        }
        model.addAttribute("currentUser", teacher); model.addAttribute("teacherClass", clazz); model.addAttribute("students", students);
        model.addAttribute("statusByUsername", statuses); model.addAttribute("today", LocalDate.now());
        model.addAttribute("studentSummaries", summaries); model.addAttribute("attendanceRows", attendanceRows(filtered));
        model.addAttribute("selectedStudent", selectedStudent); model.addAttribute("from", fromDate == null ? "" : fromDate.toString());
        model.addAttribute("to", toDate == null ? "" : toDate.toString()); model.addAttribute("lowOnly", lowOnly);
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

    /** Bulk attendance upload for the assigned class teacher only. */
    @PostMapping("/teacher/upload_attendance")
    public String uploadTeacherAttendance(@RequestParam("file") MultipartFile file, HttpSession session) {
        User teacher = teacher(session);
        if (teacher == null) return "redirect:/";
        if (file == null || file.isEmpty()) return "redirect:/teacher/attendance?error=no_file";

        String school = school(teacher);
        SchoolClass clazz = assignedClass(teacher, school);
        if (clazz == null) return "redirect:/teacher/attendance?error=no_class";

        try (InputStream input = file.getInputStream(); Workbook workbook = new XSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            List<Attendance> toSave = new ArrayList<>();
            for (Row row : sheet) {
                if (row.getRowNum() == 0) continue;
                String username = cellText(row.getCell(0), formatter);
                if (username.isBlank()) continue;
                LocalDate date = cellDate(row.getCell(1), formatter);
                if (date == null) date = LocalDate.now();
                String status = cellText(row.getCell(2), formatter).toUpperCase();
                if (!("PRESENT".equals(status) || "ABSENT".equals(status) || "PERMISSION".equals(status))) continue;

                User student = userRepository.findByUsername(username).orElse(null);
                if (student == null || !"STUDENT".equalsIgnoreCase(student.getRole())
                        || !school.equals(school(student)) || !clazz.getName().equalsIgnoreCase(student.getClassName())) continue;

                Attendance attendance = attendanceRepository.findByUsernameAndAttendanceDate(username, date)
                        .stream().findFirst().orElseGet(Attendance::new);
                attendance.setUsername(username);
                attendance.setClassName(clazz.getName());
                attendance.setSchoolCode(school);
                attendance.setAttendanceDate(date);
                attendance.setStatus(status);
                attendance.setRecordedBy(teacher.getUsername());
                toSave.add(attendance);
            }
            if (!toSave.isEmpty()) attendanceRepository.saveAll(toSave);
            return "redirect:/teacher/attendance?saved=upload";
        } catch (Exception e) {
            return "redirect:/teacher/attendance?error=upload_failed";
        }
    }

    private String cellText(Cell cell, DataFormatter formatter) {
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private LocalDate cellDate(Cell cell, DataFormatter formatter) {
        if (cell == null) return null;
        try {
            if (DateUtil.isCellDateFormatted(cell)) return cell.getLocalDateTimeCellValue().toLocalDate();
        } catch (Exception ignored) { }
        String value = formatter.formatCellValue(cell).trim();
        if (value.isBlank()) return null;
        try { return LocalDate.parse(value); } catch (Exception ignored) { return null; }
    }

    @GetMapping("/admin/attendance/report.pdf")
    public ResponseEntity<byte[]> adminAttendancePdf(HttpSession session,
                                                     @RequestParam(value = "className", required = false, defaultValue = "") String className,
                                                     @RequestParam(value = "studentUsername", required = false, defaultValue = "") String studentUsername,
                                                     @RequestParam(value = "from", required = false, defaultValue = "") String from,
                                                     @RequestParam(value = "to", required = false, defaultValue = "") String to,
                                                     @RequestParam(value = "lowOnly", required = false, defaultValue = "false") boolean lowOnly) {
        User admin = admin(session);
        if (admin == null) return redirectPdf();
        String schoolCode = school(admin);
        String selectedClass = trim(className), selectedStudent = trim(studentUsername);
        LocalDate fromDate = parseDate(from), toDate = parseDate(to);
        List<User> students = userRepository.findBySchoolCodeAndRoleOrderByFirstNameAsc(schoolCode, "STUDENT").stream()
                .filter(student -> selectedClass.isBlank() || selectedClass.equalsIgnoreCase(student.getClassName())).toList();
        List<Attendance> records = attendanceRepository.findAll().stream()
                .filter(record -> schoolCode.equals(school(record.getSchoolCode())) && inRange(record.getAttendanceDate(), fromDate, toDate)
                        && (selectedClass.isBlank() || selectedClass.equalsIgnoreCase(record.getClassName()))
                        && (selectedStudent.isBlank() || selectedStudent.equalsIgnoreCase(record.getUsername())))
                .toList();
        return attendancePdf("School attendance report", schoolCode, selectedClass, selectedStudent, fromDate, toDate, lowOnly, students, records);
    }

    @GetMapping("/teacher/attendance/report.pdf")
    public ResponseEntity<byte[]> teacherAttendancePdf(HttpSession session,
                                                       @RequestParam(value = "studentUsername", required = false, defaultValue = "") String studentUsername,
                                                       @RequestParam(value = "from", required = false, defaultValue = "") String from,
                                                       @RequestParam(value = "to", required = false, defaultValue = "") String to,
                                                       @RequestParam(value = "lowOnly", required = false, defaultValue = "false") boolean lowOnly) {
        User teacher = teacher(session);
        if (teacher == null) return redirectPdf();
        String schoolCode = school(teacher);
        SchoolClass clazz = assignedClass(teacher, schoolCode);
        if (clazz == null) return pdf(pdfReportService.create("Attendance report", List.of("Mwalimu hajapangiwa darasa.")), "attendance.pdf");
        String selectedStudent = trim(studentUsername);
        LocalDate fromDate = parseDate(from), toDate = parseDate(to);
        List<User> students = userRepository.findBySchoolCodeAndClassNameAndRoleOrderByFirstNameAsc(schoolCode, clazz.getName(), "STUDENT");
        List<Attendance> records = attendanceRepository.findAll().stream()
                .filter(record -> schoolCode.equals(school(record.getSchoolCode())) && clazz.getName().equalsIgnoreCase(record.getClassName())
                        && inRange(record.getAttendanceDate(), fromDate, toDate)
                        && (selectedStudent.isBlank() || selectedStudent.equalsIgnoreCase(record.getUsername()))).toList();
        return attendancePdf("Class attendance report", schoolCode, clazz.getName(), selectedStudent, fromDate, toDate, lowOnly, students, records);
    }

    private ResponseEntity<byte[]> attendancePdf(String title, String schoolCode, String className, String selectedStudent,
                                                  LocalDate fromDate, LocalDate toDate, boolean lowOnly,
                                                  List<User> students, List<Attendance> records) {
        List<AttendanceStudentSummary> summaries = attendanceStudentSummaries(students, records);
        Set<String> lowStudents = summaries.stream().filter(AttendanceStudentSummary::isLow).map(AttendanceStudentSummary::getUsername).collect(java.util.stream.Collectors.toSet());
        if (lowOnly) {
            records = records.stream().filter(record -> lowStudents.contains(record.getUsername())).toList();
            summaries = summaries.stream().filter(AttendanceStudentSummary::isLow).toList();
        }
        List<String> lines = new ArrayList<>();
        lines.add("School: " + schoolCode + " | Class: " + (className.isBlank() ? "All" : className));
        lines.add("Student: " + (selectedStudent.isBlank() ? "All" : selectedStudent) + " | Period: " + (fromDate == null ? "All" : fromDate) + " - " + (toDate == null ? "All" : toDate));
        lines.add("Low attendance filter: " + lowOnly + " | Generated: " + LocalDate.now());
        lines.add(""); lines.add("STUDENT SUMMARY (PRESENT / TOTAL / PERCENT)");
        for (AttendanceStudentSummary summary : summaries) lines.add(summary.getUsername() + " | " + summary.getStudentName() + " | " + summary.getPresent() + "/" + summary.getTotal() + " | " + format(summary.getPercentage()) + "%");
        lines.add(""); lines.add("DATE | REG NO | STUDENT | CLASS | STATUS");
        for (AttendanceReportRow row : attendanceRows(records)) lines.add(row.getDate() + " | " + row.getUsername() + " | " + row.getStudentName() + " | " + row.getClassName() + " | " + row.getStatus());
        return pdf(pdfReportService.create(title, lines), "attendance-report.pdf");
    }

    private List<AttendanceStudentSummary> attendanceStudentSummaries(List<User> students, List<Attendance> records) {
        return students.stream().map(student -> {
            List<Attendance> mine = records.stream().filter(record -> student.getUsername().equalsIgnoreCase(record.getUsername())).toList();
            long present = mine.stream().filter(record -> "PRESENT".equalsIgnoreCase(record.getStatus())).count();
            long absent = mine.stream().filter(record -> "ABSENT".equalsIgnoreCase(record.getStatus())).count();
            long permission = mine.stream().filter(record -> "PERMISSION".equalsIgnoreCase(record.getStatus())).count();
            double percentage = mine.isEmpty() ? 0 : (present * 100.0) / mine.size();
            return new AttendanceStudentSummary(student.getUsername(), displayName(student), student.getClassName(), mine.size(), present, absent, permission, percentage, mine.isEmpty() || percentage < 75);
        }).toList();
    }

    private ClassAttendanceSummary classAttendanceSummary(String className, List<Attendance> records) {
        List<Attendance> mine = records.stream().filter(record -> className.equalsIgnoreCase(record.getClassName())).toList();
        long present = mine.stream().filter(record -> "PRESENT".equalsIgnoreCase(record.getStatus())).count();
        return new ClassAttendanceSummary(className, mine.size(), present, mine.isEmpty() ? 0 : (present * 100.0) / mine.size());
    }

    private List<AttendanceReportRow> attendanceRows(List<Attendance> records) {
        Map<String, User> users = new HashMap<>();
        records.forEach(record -> userRepository.findByUsername(record.getUsername()).ifPresent(user -> users.put(record.getUsername(), user)));
        return records.stream().sorted(Comparator.comparing(Attendance::getAttendanceDate, Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .map(record -> new AttendanceReportRow(record.getUsername(), users.containsKey(record.getUsername()) ? displayName(users.get(record.getUsername())) : record.getUsername(), record.getClassName(), record.getAttendanceDate(), record.getStatus())).toList();
    }

    private String displayName(User user) { return ((user.getFirstName() == null ? "" : user.getFirstName()) + " " + (user.getLastName() == null ? "" : user.getLastName())).trim(); }
    private String trim(String value) { return value == null ? "" : value.trim(); }
    private String format(double value) { return String.format(java.util.Locale.ROOT, "%.1f", value); }
    private LocalDate parseDate(String value) { try { return trim(value).isBlank() ? null : LocalDate.parse(trim(value)); } catch (Exception ignored) { return null; } }
    private boolean inRange(LocalDate date, LocalDate from, LocalDate to) { return date != null && (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to)); }
    private ResponseEntity<byte[]> pdf(byte[] bytes, String filename) { return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"").contentType(MediaType.APPLICATION_PDF).body(bytes); }
    private ResponseEntity<byte[]> redirectPdf() { return ResponseEntity.status(302).header(HttpHeaders.LOCATION, "/").build(); }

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
