package com.amatuer3.demo.controller;

import com.amatuer3.demo.Repository.UserRepository;
import com.amatuer3.demo.Repository.SchoolClassRepository;
import com.amatuer3.demo.Repository.AttendanceRepository;
import com.amatuer3.demo.Repository.SubjectRepository;
import com.amatuer3.demo.Repository.ClassSubjectRepository;
import com.amatuer3.demo.Repository.ResultRepository;
import com.amatuer3.demo.model.Result;
import com.amatuer3.demo.model.Subject;
import com.amatuer3.demo.model.User;
import com.amatuer3.demo.model.SchoolClass;
import com.amatuer3.demo.model.ClassSubject;
import com.amatuer3.demo.model.ClassSummary;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDateTime;
import java.util.Optional;
import java.time.LocalDate;
import java.util.UUID;
import java.util.List;
import java.util.ArrayList;
import java.util.stream.Collectors;

@Controller
public class LoginController {
    private final UserRepository userRepository;
    private final JavaMailSender mailSender;
    private final PasswordEncoder passwordEncoder;
    private final SchoolClassRepository schoolClassRepository;
    private final AttendanceRepository attendanceRepository;
    private final SubjectRepository subjectRepository;
    private final ClassSubjectRepository classSubjectRepository;
    private final ResultRepository resultRepository;

    @Value("${app.public-url:http://localhost:8080}")
    private String publicUrl;

    public LoginController(UserRepository userRepository, JavaMailSender mailSender,
                           PasswordEncoder passwordEncoder, SchoolClassRepository schoolClassRepository,
                           AttendanceRepository attendanceRepository, SubjectRepository subjectRepository,
                           ClassSubjectRepository classSubjectRepository, ResultRepository resultRepository) {
        this.userRepository = userRepository;
        this.mailSender = mailSender;
        this.passwordEncoder = passwordEncoder;
        this.schoolClassRepository = schoolClassRepository;
        this.attendanceRepository = attendanceRepository;
        this.subjectRepository = subjectRepository;
        this.classSubjectRepository = classSubjectRepository;
        this.resultRepository = resultRepository;
    }

    @GetMapping("/")
    public String showLogin() { return "Login"; }

    @PostMapping("/login")
    public String handleLogin(@RequestParam String username, @RequestParam String password,
                              HttpSession session, Model model) {
        Optional<User> userOpt = userRepository.findByUsername(username.trim());
        if (userOpt.isEmpty() || !matchesPassword(userOpt.get(), password)) {
            model.addAttribute("error", "Namba ya usajili au nenosiri si sahihi.");
            return "Login";
        }
        User user = userOpt.get();
        user.setSchoolCode(defaultSchool(user.getSchoolCode()));
        if (!isBcrypt(user.getPassword())) {
            user.setPassword(passwordEncoder.encode(password));
            userRepository.save(user);
        }
        session.setAttribute("loggedInUser", user);
        String role = safeRole(user.getRole());
        if ("ADMIN".equals(role)) return "redirect:/admin_dashboard";
        if ("TEACHER".equals(role)) return "redirect:/teacher_dashboard";
        return "redirect:/student_dashboard";
    }

    @GetMapping("/admin_dashboard")
    public String showAdminDashboard(HttpSession session, Model model) {
        User user = requireRole(session, "ADMIN");
        if (user == null) return "redirect:/";
        model.addAttribute("currentUser", user);
        model.addAttribute("classSummaries", classSummaries(user));
        return "admin_dashboard";
    }

    private List<ClassSummary> classSummaries(User admin) {
        String school = defaultSchool(admin.getSchoolCode());
        List<ClassSummary> summaries = new ArrayList<>();
        for (SchoolClass clazz : schoolClassRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school)) {
            List<User> students = userRepository.findBySchoolCodeAndClassNameAndRoleOrderByFirstNameAsc(
                    school, clazz.getName(), "STUDENT");
            String teacherName = "Bado amepangiwa";
            if (clazz.getTeacherUsername() != null && !clazz.getTeacherUsername().isBlank()) {
                teacherName = userRepository.findByUsername(clazz.getTeacherUsername())
                        .map(teacher -> ((teacher.getFirstName() == null ? "" : teacher.getFirstName()) + " "
                                + (teacher.getLastName() == null ? "" : teacher.getLastName())).trim())
                        .filter(name -> !name.isBlank())
                        .orElse(clazz.getTeacherUsername());
            }
            List<Subject> subjects = classSubjectRepository
                    .findBySchoolCodeAndClassNameAndActiveTrueOrderBySubjectCodeAsc(school, clazz.getName())
                    .stream()
                    .map(ClassSubject::getSubjectCode)
                    .map(code -> subjectRepository.findBySchoolCodeAndCode(school, code).orElse(null))
                    .filter(java.util.Objects::nonNull)
                    .toList();
            List<Result> results = resultRepository.findAll().stream()
                    .filter(result -> school.equals(defaultSchool(result.getSchoolCode()))
                            && clazz.getName().equalsIgnoreCase(result.getClassName()))
                    .toList();
            double averageMarks = results.isEmpty() ? 0 : results.stream().mapToInt(Result::getMarks).average().orElse(0);
            java.util.Map<String, List<Result>> resultsByStudent = results.stream().collect(Collectors.groupingBy(Result::getUsername));
            long passed = resultsByStudent.values().stream().filter(items -> items.stream().mapToInt(Result::getMarks).average().orElse(0) >= 30).count();
            double passPercentage = resultsByStudent.isEmpty() ? 0 : (passed * 100.0) / resultsByStudent.size();
            long gradeA = results.stream().filter(result -> "A".equalsIgnoreCase(result.getGrade())).count();
            long gradeB = results.stream().filter(result -> "B".equalsIgnoreCase(result.getGrade())).count();
            long gradeC = results.stream().filter(result -> "C".equalsIgnoreCase(result.getGrade())).count();
            long gradeD = results.stream().filter(result -> "D".equalsIgnoreCase(result.getGrade())).count();
            long gradeF = results.stream().filter(result -> "F".equalsIgnoreCase(result.getGrade())).count();
            List<com.amatuer3.demo.model.Attendance> attendance = attendanceRepository.findAll().stream()
                    .filter(record -> school.equals(defaultSchool(record.getSchoolCode()))
                            && clazz.getName().equalsIgnoreCase(record.getClassName()))
                    .toList();
            long present = attendance.stream().filter(record -> "PRESENT".equalsIgnoreCase(record.getStatus())).count();
            double attendancePercentage = attendance.isEmpty() ? 0 : (present * 100.0) / attendance.size();
            summaries.add(new ClassSummary(clazz.getName(), clazz.getLevel(), clazz.getStream(),
                    clazz.getCombination(), teacherName, students.size(), subjects, results.size(), passPercentage,
                    averageMarks, gradeA, gradeB, gradeC, gradeD, gradeF, attendancePercentage));
        }
        return summaries;
    }

    @GetMapping("/teacher_dashboard")
    public String showTeacherDashboard(HttpSession session, Model model) {
        User user = requireRole(session, "TEACHER");
        if (user == null) return "redirect:/";
        model.addAttribute("currentUser", user);
        String school = defaultSchool(user.getSchoolCode());
        var clazz = user.getClassName() == null ? null : schoolClassRepository.findBySchoolCodeAndName(school, user.getClassName().trim()).orElse(null);
        if (clazz == null) {
            clazz = schoolClassRepository.findBySchoolCodeAndTeacherUsernameAndActiveTrue(school, user.getUsername()).orElse(null);
            if (clazz != null && (user.getClassName() == null || user.getClassName().isBlank())) {
                user.setClassName(clazz.getName());
                userRepository.save(user);
                session.setAttribute("loggedInUser", user);
            }
        }
        SchoolClass dashboardClass = clazz;
        model.addAttribute("teacherClass", dashboardClass);
        List<User> classStudents = dashboardClass == null ? java.util.List.of() : userRepository.findBySchoolCodeAndClassNameAndRoleOrderByFirstNameAsc(school, dashboardClass.getName(), "STUDENT");
        model.addAttribute("students", classStudents);
        model.addAttribute("todayAttendance", dashboardClass == null ? 0 : attendanceRepository.findBySchoolCodeAndClassNameAndAttendanceDateOrderByUsernameAsc(school, dashboardClass.getName(), LocalDate.now()).size());
        List<Result> classResults = dashboardClass == null ? java.util.List.of() : resultRepository.findAll().stream()
                .filter(result -> school.equals(defaultSchool(result.getSchoolCode())) && dashboardClass.getName().equalsIgnoreCase(result.getClassName()))
                .toList();
        java.util.Map<String, List<Result>> resultsByStudent = classResults.stream().collect(Collectors.groupingBy(Result::getUsername));
        long passedResults = resultsByStudent.values().stream().filter(items -> items.stream().mapToInt(Result::getMarks).average().orElse(0) >= 30).count();
        model.addAttribute("classPassPercentage", resultsByStudent.isEmpty() ? 0 : (passedResults * 100.0) / resultsByStudent.size());
        model.addAttribute("classAverage", classResults.isEmpty() ? 0 : classResults.stream().mapToInt(Result::getMarks).average().orElse(0));
        List<com.amatuer3.demo.model.Attendance> classAttendance = dashboardClass == null ? java.util.List.of() : attendanceRepository.findAll().stream()
                .filter(record -> school.equals(defaultSchool(record.getSchoolCode())) && dashboardClass.getName().equalsIgnoreCase(record.getClassName()))
                .toList();
        long presentAttendance = classAttendance.stream().filter(record -> "PRESENT".equalsIgnoreCase(record.getStatus())).count();
        model.addAttribute("classAttendancePercentage", classAttendance.isEmpty() ? 0 : (presentAttendance * 100.0) / classAttendance.size());
        return "teacher_dashboard";
    }

    @GetMapping("/student_dashboard")
    public String showStudentDashboard(HttpSession session, Model model) {
        User user = requireRole(session, "STUDENT");
        if (user == null) return "redirect:/";
        model.addAttribute("currentUser", user);
        model.addAttribute("studentClass", user.getClassName());
        model.addAttribute("subjects", subjectsForStudent(user));
        return "student_dashboard";
    }

    private List<Subject> subjectsForStudent(User student) {
        String school = defaultSchool(student.getSchoolCode());
        if (student.getClassName() == null || student.getClassName().isBlank()) return List.of();
        return classSubjectRepository.findBySchoolCodeAndClassNameAndActiveTrueOrderBySubjectCodeAsc(school, student.getClassName().trim())
                .stream().map(link -> subjectRepository.findBySchoolCodeAndCode(school, link.getSubjectCode()).orElse(null))
                .filter(java.util.Objects::nonNull).collect(Collectors.toList());
    }

    @GetMapping("/change_password")
    public String showChangePasswordPage(HttpSession session) {
        return session.getAttribute("loggedInUser") == null ? "redirect:/" : "ResetPassword";
    }

    @PostMapping("/change_password")
    public String handlePasswordChange(@RequestParam String oldPassword, @RequestParam String newPassword,
                                       HttpSession session, Model model) {
        User loggedInUser = (User) session.getAttribute("loggedInUser");
        if (loggedInUser == null) return "redirect:/";
        if (newPassword == null || newPassword.length() < 8 || !matchesPassword(loggedInUser, oldPassword)) {
            model.addAttribute("error", "Nenosiri la zamani si sahihi au jipya ni fupi (angalau herufi 8).");
            return "ResetPassword";
        }
        User user = userRepository.findById(loggedInUser.getId()).orElse(null);
        if (user == null) return "redirect:/";
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        session.setAttribute("loggedInUser", user);
        model.addAttribute("message", "Nenosiri limebadilishwa kikamilifu.");
        return "ResetPassword";
    }

    @GetMapping("/forgot_password")
    public String showForgotPassword() { return "Forgot"; }

    @PostMapping("/forgot_password")
    public String processForgotPassword(@RequestParam String email, Model model) {
        String generic = "Kama barua pepe ipo, kiungo cha kubadili nenosiri kimetumwa.";
        Optional<User> userOpt = userRepository.findByEmail(email.trim().toLowerCase());
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            user.setResetToken(UUID.randomUUID().toString());
            user.setResetTokenExpiresAt(LocalDateTime.now().plusMinutes(30));
            userRepository.save(user);
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setTo(user.getEmail());
                message.setSubject("Amateur System - Password reset");
                message.setText("Habari " + user.getFirstName() + ",\n\n" +
                        "Tumia kiungo hiki ndani ya dakika 30 kubadili nenosiri: " +
                        publicUrl.replaceAll("/$", "") + "/reset_password?token=" + user.getResetToken());
                mailSender.send(message);
            } catch (Exception ignored) { }
        }
        model.addAttribute("message", generic);
        return "Forgot";
    }

    @GetMapping("/reset_password")
    public String showResetPasswordForm(@RequestParam String token, Model model) {
        if (validToken(token)) {
            model.addAttribute("token", token);
            return "ResetPassword";
        }
        model.addAttribute("error", "Kiungo kimekwisha muda wake. Omba kingine.");
        return "Forgot";
    }

    @PostMapping("/update_password")
    public String updatePassword(@RequestParam String token, @RequestParam String password, Model model) {
        if (password == null || password.length() < 8) {
            model.addAttribute("token", token);
            model.addAttribute("error", "Nenosiri lazima liwe na angalau herufi 8.");
            return "ResetPassword";
        }
        User user = userRepository.findByResetToken(token).orElse(null);
        if (user == null || !validToken(user)) {
            model.addAttribute("error", "Kiungo si sahihi au kimekwisha muda wake.");
            return "Forgot";
        }
        user.setPassword(passwordEncoder.encode(password));
        user.setResetToken(null);
        user.setResetTokenExpiresAt(null);
        userRepository.save(user);
        model.addAttribute("message", "Nenosiri limebadilishwa. Ingia sasa.");
        return "Login";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }

    private boolean matchesPassword(User user, String candidate) {
        if (user.getPassword() == null || candidate == null) return false;
        return isBcrypt(user.getPassword()) ? passwordEncoder.matches(candidate, user.getPassword())
                : user.getPassword().equals(candidate)
                || (user.getMiddleName() != null && user.getPassword().isBlank()
                    && user.getMiddleName().equalsIgnoreCase(candidate));
    }
    private boolean isBcrypt(String value) { return value != null && value.startsWith("$2"); }
    private String safeRole(String role) { return role == null ? "STUDENT" : role.trim().toUpperCase(); }
    private String defaultSchool(String code) { return code == null || code.isBlank() ? "DEFAULT" : code; }
    private User requireRole(HttpSession session, String role) {
        User user = (User) session.getAttribute("loggedInUser");
        return user != null && role.equalsIgnoreCase(user.getRole()) ? user : null;
    }
    private boolean validToken(String token) {
        return token != null && userRepository.findByResetToken(token).map(this::validToken).orElse(false);
    }
    private boolean validToken(User user) {
        return user.getResetTokenExpiresAt() != null && user.getResetTokenExpiresAt().isAfter(LocalDateTime.now());
    }
}
