package com.amatuer3.demo.controller;

import com.amatuer3.demo.model.User;
import com.amatuer3.demo.model.Subject;
import com.amatuer3.demo.model.SchoolClass;
import com.amatuer3.demo.model.ClassSubject;
import com.amatuer3.demo.Repository.UserRepository;
import com.amatuer3.demo.Repository.SubjectRepository;
import com.amatuer3.demo.Repository.SchoolClassRepository;
import com.amatuer3.demo.Repository.ClassSubjectRepository;
import com.amatuer3.demo.service.CurriculumCatalog;
import jakarta.servlet.http.HttpSession;
import org.springframework.ui.Model;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Controller;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.time.LocalDateTime;

@Controller
public class AdminController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private SchoolClassRepository schoolClassRepository;

    @Autowired
    private ClassSubjectRepository classSubjectRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JavaMailSender mailSender;

    @Value("${app.public-url:http://localhost:8080}")
    private String publicUrl;

    @GetMapping("/admin/subjects")
    public String subjectManagement(HttpSession session, Model model) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        ensureCurriculumCatalog(school);
        model.addAttribute("subjects", subjectRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school));
        List<SchoolClass> classes = schoolClassRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school);
        classes.forEach(clazz -> assignCoreSubjects(school, clazz.getName()));
        model.addAttribute("classes", classes);
        model.addAttribute("teachers", userRepository.findBySchoolCodeAndRoleOrderByFirstNameAsc(school, "TEACHER"));
        model.addAttribute("classSubjects", classSubjectRepository.findBySchoolCodeAndActiveTrueOrderByClassNameAscSubjectCodeAsc(school));
        model.addAttribute("currentUser", admin);
        return "subjects";
    }

    @PostMapping("/admin/subjects")
    public String createSubject(@RequestParam String name, @RequestParam String code, HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        String cleanCode = code.trim().toUpperCase();
        if (!name.isBlank() && !cleanCode.isBlank() && subjectRepository.findBySchoolCodeAndCode(school, cleanCode).isEmpty()) {
            Subject subject = new Subject();
            subject.setName(name.trim()); subject.setCode(cleanCode); subject.setSchoolCode(school);
            subjectRepository.save(subject);
        }
        return "redirect:/admin/subjects";
    }

    @PostMapping("/admin/classes")
    public String createClass(@RequestParam String name, @RequestParam(required = false, defaultValue = "") String level,
                              @RequestParam(required = false, defaultValue = "") String stream,
                              @RequestParam(required = false, defaultValue = "") String combination,
                              @RequestParam(required = false, defaultValue = "") String teacherUsername,
                              @RequestParam(required = false, defaultValue = "") String academicYear,
                              HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        ensureCurriculumCatalog(school);
        if (!name.isBlank() && schoolClassRepository.findBySchoolCodeAndName(school, name.trim()).isEmpty()) {
            SchoolClass clazz = new SchoolClass();
            clazz.setName(name.trim()); clazz.setLevel(level.trim()); clazz.setStream(stream.trim().toUpperCase());
            clazz.setCombination(combination.trim()); clazz.setAcademicYear(academicYear.trim());
            clazz.setSchoolCode(school);
            if (!teacherUsername.isBlank()) {
                User teacher = userRepository.findByUsername(teacherUsername.trim()).orElse(null);
                if (teacher != null && "TEACHER".equalsIgnoreCase(teacher.getRole()) && school.equals(school(teacher))) {
                    clazz.setTeacherUsername(teacher.getUsername());
                    teacher.setClassName(clazz.getName());
                    userRepository.save(teacher);
                }
            }
            schoolClassRepository.save(clazz);
            assignCoreSubjects(school, clazz.getName());
        }
        return "redirect:/admin/subjects";
    }

    @PostMapping("/admin/class-subjects")
    public String assignSubjectToClass(@RequestParam String className, @RequestParam String subjectCode,
                                       HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        String cleanClass = className.trim();
        String cleanSubject = subjectCode.trim().toUpperCase();
        if (schoolClassRepository.findBySchoolCodeAndName(school, cleanClass).isPresent()
                && subjectRepository.findBySchoolCodeAndCode(school, cleanSubject).isPresent()) {
            ClassSubject link = classSubjectRepository.findBySchoolCodeAndClassNameAndSubjectCode(school, cleanClass, cleanSubject)
                    .orElseGet(ClassSubject::new);
            link.setSchoolCode(school); link.setClassName(cleanClass); link.setSubjectCode(cleanSubject); link.setActive(true);
            classSubjectRepository.save(link);
        }
        return "redirect:/admin/subjects?success=class_subject";
    }

    /** Returns the current checkbox state without reloading the admin page. */
    @GetMapping("/admin/class-subjects")
    @ResponseBody
    public List<String> subjectsForClass(@RequestParam String className, HttpSession session) {
        User admin = admin(session);
        if (admin == null || className == null || className.isBlank()) return List.of();
        return classSubjectRepository.findBySchoolCodeAndClassNameAndActiveTrueOrderBySubjectCodeAsc(
                        school(admin), className.trim())
                .stream().map(ClassSubject::getSubjectCode).toList();
    }

    /**
     * Saves the complete checkbox selection in one request. The browser calls this
     * on every checkbox change, so administrators see the update immediately and
     * never have to leave the page or assign subjects one at a time.
     */
    @PostMapping("/admin/class-subjects/bulk")
    @ResponseBody
    public java.util.Map<String, Object> saveClassSubjects(
            @RequestParam String className,
            @RequestParam(required = false) List<String> subjectCodes,
            HttpSession session) {
        java.util.Map<String, Object> response = new LinkedHashMap<>();
        User admin = admin(session);
        if (admin == null) {
            response.put("ok", false); response.put("message", "Session expired");
            return response;
        }
        String school = school(admin);
        String cleanClass = className == null ? "" : className.trim();
        if (cleanClass.isBlank() || schoolClassRepository.findBySchoolCodeAndName(school, cleanClass).isEmpty()) {
            response.put("ok", false); response.put("message", "Darasa halipo");
            return response;
        }

        Set<String> selected = new LinkedHashSet<>();
        for (String rawCode : subjectCodes == null ? List.<String>of() : subjectCodes) {
            if (rawCode == null || rawCode.isBlank()) continue;
            String code = rawCode.trim().toUpperCase();
            if (subjectRepository.findBySchoolCodeAndCode(school, code).isPresent()) selected.add(code);
        }

        List<ClassSubject> links = classSubjectRepository
                .findBySchoolCodeAndClassNameOrderBySubjectCodeAsc(school, cleanClass);
        Set<String> existing = new LinkedHashSet<>();
        for (ClassSubject link : links) {
            existing.add(link.getSubjectCode().toUpperCase());
            link.setActive(selected.contains(link.getSubjectCode().toUpperCase()));
        }
        for (String code : selected) {
            if (!existing.contains(code)) {
                ClassSubject link = new ClassSubject();
                link.setSchoolCode(school); link.setClassName(cleanClass);
                link.setSubjectCode(code); link.setActive(true);
                links.add(link);
            }
        }
        classSubjectRepository.saveAll(links);
        response.put("ok", true);
        response.put("className", cleanClass);
        response.put("count", selected.size());
        return response;
    }

    @PostMapping("/admin/class-subjects/remove")
    public String removeSubjectFromClass(@RequestParam Long id, HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        classSubjectRepository.findById(id).filter(link -> school(admin).equals(school(link.getSchoolCode()))).ifPresent(link -> {
            link.setActive(false);
            classSubjectRepository.save(link);
        });
        return "redirect:/admin/subjects?success=subject_removed";
    }

    @PostMapping("/admin/subjects/bulk")
    public String createSubjectsFromCatalog(@RequestParam String catalog, HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        for (String rawLine : catalog == null ? new String[0] : catalog.split("\\R")) {
            String line = rawLine.trim();
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] parts = line.split("\\s*[|,;\\t]\\s*", 2);
            if (parts.length < 2) continue;
            String code = parts[0].trim().toUpperCase();
            String name = parts[1].trim();
            if (!code.isBlank() && !name.isBlank() && subjectRepository.findBySchoolCodeAndCode(school, code).isEmpty()) {
                Subject subject = new Subject(); subject.setCode(code); subject.setName(name); subject.setSchoolCode(school);
                subjectRepository.save(subject);
            }
        }
        return "redirect:/admin/subjects?success=subjects_catalog";
    }

    @PostMapping("/admin/teachers")
    public String createTeacher(@RequestParam String username, @RequestParam String firstName,
                                @RequestParam(required = false, defaultValue = "") String middleName,
                                @RequestParam(required = false, defaultValue = "") String lastName,
                                @RequestParam String email,
                                @RequestParam(required = false, defaultValue = "") String className,
                                HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        if (username == null || username.isBlank() || firstName == null || firstName.isBlank()
                || email == null || email.isBlank()) {
            return "redirect:/admin/subjects?error=teacher_required";
        }
        if (userRepository.findByUsername(username.trim()).isPresent()) {
            return "redirect:/admin/subjects?error=teacher_username_exists";
        }
        if (userRepository.findByEmail(email.trim().toLowerCase()).isPresent()) {
            return "redirect:/admin/subjects?error=teacher_email_exists";
        }
        User teacher = new User();
        teacher.setUsername(username.trim()); teacher.setFirstName(firstName.trim());
        teacher.setMiddleName(middleName.trim()); teacher.setLastName(lastName.trim());
        teacher.setEmail(email.trim().toLowerCase());
        // Do not ask the administrator to invent or transmit a password. A random
        // placeholder blocks login until the teacher chooses a password through the
        // one-time email link below.
        teacher.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        teacher.setRole("TEACHER"); teacher.setSchoolCode(school(admin));
        teacher.setResetToken(UUID.randomUUID().toString());
        teacher.setResetTokenExpiresAt(LocalDateTime.now().plusHours(24));
        String assignedClassName = className.trim();
        if (!assignedClassName.isBlank() && schoolClassRepository.findBySchoolCodeAndName(school(admin), assignedClassName).isPresent()) {
            teacher.setClassName(assignedClassName);
        }
        userRepository.save(teacher);
        if (!assignedClassName.isBlank()) {
            schoolClassRepository.findBySchoolCodeAndName(school(admin), assignedClassName).ifPresent(clazz -> {
                clazz.setTeacherUsername(teacher.getUsername());
                schoolClassRepository.save(clazz);
            });
        }
        boolean invitationSent = sendTeacherInvitation(teacher);
        return "redirect:/admin/subjects?success=" + (invitationSent ? "teacher_invited" : "teacher_email");
    }

    private boolean sendTeacherInvitation(User teacher) {
        try {
            String link = publicUrl.replaceAll("/$", "") + "/reset_password?token=" + teacher.getResetToken();
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(teacher.getEmail());
            message.setSubject("Amateur System - Weka nenosiri la mwalimu");
            message.setText("Habari " + teacher.getFirstName() + ",\n\n"
                    + "Akaunti yako ya mwalimu imeundwa kwenye Amateur System.\n"
                    + "Username: " + teacher.getUsername() + "\n\n"
                    + "Fungua kiungo hiki ndani ya saa 24 kuweka nenosiri lako mwenyewe:\n"
                    + link + "\n\n"
                    + "Usimpe mtu mwingine kiungo hiki.");
            mailSender.send(message);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /** Remove a teacher's class assignment while keeping the teacher account. */
    @PostMapping("/admin/teachers/unassign")
    @Transactional
    public String unassignTeacher(@RequestParam String username, HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        User teacher = userRepository.findByUsername(username == null ? "" : username.trim()).orElse(null);
        if (teacher == null || !"TEACHER".equalsIgnoreCase(teacher.getRole()) || !school.equals(school(teacher))) {
            return "redirect:/admin/subjects?error=teacher_not_found";
        }
        for (SchoolClass clazz : schoolClassRepository.findBySchoolCodeAndTeacherUsername(school, teacher.getUsername())) {
            clazz.setTeacherUsername(null);
            schoolClassRepository.save(clazz);
        }
        teacher.setClassName(null);
        userRepository.save(teacher);
        return "redirect:/admin/subjects?success=teacher_unassigned";
    }

    /** Permanently remove a teacher account and clear every class assignment for it. */
    @PostMapping("/admin/teachers/delete")
    @Transactional
    public String deleteTeacher(@RequestParam String username, HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        User teacher = userRepository.findByUsername(username == null ? "" : username.trim()).orElse(null);
        if (teacher == null || !"TEACHER".equalsIgnoreCase(teacher.getRole()) || !school.equals(school(teacher))) {
            return "redirect:/admin/subjects?error=teacher_not_found";
        }
        for (SchoolClass clazz : schoolClassRepository.findBySchoolCodeAndTeacherUsername(school, teacher.getUsername())) {
            clazz.setTeacherUsername(null);
            schoolClassRepository.save(clazz);
        }
        userRepository.delete(teacher);
        return "redirect:/admin/subjects?success=teacher_deleted";
    }

    // 1. NJIA YA KUFUNGUA UKURASA WA UPLOAD
    @GetMapping("/admin/upload_page")
    public String showNewStudentPage(HttpSession session, Model model) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        model.addAttribute("classes", schoolClassRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school(admin)));
        model.addAttribute("currentUser", admin);
        return "new"; // Inatafuta templates/new.html
    }

    @PostMapping("/admin/students")
    public String createStudent(@RequestParam String username, @RequestParam String firstName,
                                @RequestParam String middleName, @RequestParam(required = false, defaultValue = "") String lastName,
                                @RequestParam(required = false, defaultValue = "") String className,
                                @RequestParam(required = false, defaultValue = "") String email,
                                HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        String cleanUsername = username.trim();
        if (cleanUsername.isBlank() || firstName.isBlank() || middleName.isBlank() || userRepository.findByUsername(cleanUsername).isPresent()) {
            return "redirect:/admin/upload_page?error=student";
        }
        User student = new User();
        student.setUsername(cleanUsername); student.setFirstName(firstName.trim()); student.setMiddleName(middleName.trim());
        student.setLastName(lastName.trim()); student.setPassword(middleName.trim()); student.setRole("STUDENT"); student.setSchoolCode(school);
        if (!email.isBlank() && userRepository.findByEmail(email.trim().toLowerCase()).isEmpty()) student.setEmail(email.trim().toLowerCase());
        if (!className.isBlank() && schoolClassRepository.findBySchoolCodeAndName(school, className.trim()).isPresent()) student.setClassName(className.trim());
        userRepository.save(student);
        return "redirect:/admin/upload_page?success=student";
    }

    // 2. NJIA YA KU-PROCESS EXCEL NA KUSAVE WANAFUNZI
    @PostMapping("/admin/upload_students")
    public String uploadStudents(@RequestParam("file") MultipartFile file, HttpSession session) {
        if (admin(session) == null) return "redirect:/";
        if (file.isEmpty()) return "redirect:/admin/upload_page?error=no_file";

        try (InputStream is = file.getInputStream();
             Workbook workbook = new XSSFWorkbook(is)) {

            Sheet sheet = workbook.getSheetAt(0);
            List<User> userList = new ArrayList<>();

            for (Row row : sheet) {
                // Ruka Header (Mstari wa kwanza)
                if (row.getRowNum() == 0) continue; 

                try {
                    // SAFETY: Ruka kama cell ya RegNo (0) au MiddleName (2) ni tupu kabisa
                    if (row.getCell(0) == null || row.getCell(2) == null) continue;

                    String regNo = cellString(row.getCell(0));
                    String fName = cellString(row.getCell(1));
                    String mName = cellString(row.getCell(2));
                    String sName = cellString(row.getCell(3));
                    String className = cellString(row.getCell(4));

                    // Muhimu: Kama jina la kati ni tupu, MySQL itakataa password (NOT NULL)
                    if (regNo.isEmpty() || mName.isEmpty()) continue;

                    // Angalia kama mwanafunzi tayari yupo kwenye database ili usirudie (Duplicate)
                    Optional<User> existingUser = userRepository.findByUsername(regNo);
                    
                    if (existingUser.isEmpty()) {
                        User user = new User();
                        user.setUsername(regNo);
                        user.setFirstName(fName);
                        user.setMiddleName(mName);
                        user.setLastName(sName);
                        
                        // HAPA NDIPO TUNASEMA PASSWORD = MIDDLE NAME
                        // Hii inazuia "password cannot be null" error
                        user.setPassword(mName); 
                        
                        user.setRole("STUDENT");
                        user.setSchoolCode(school((User) session.getAttribute("loggedInUser")));
                        setClassIfValid(user, className, school(user));
                        userList.add(user);
                    } else if (!className.isBlank() && school((User) session.getAttribute("loggedInUser")).equals(school(existingUser.get()))) {
                        User existing = existingUser.get();
                        setClassIfValid(existing, className, school(existing));
                        userList.add(existing);
                    }
                } catch (Exception e) {
                    // Kama row moja ina shida (mfano format mbaya), ruka uende inayofuata
                    System.out.println("Error reading row " + row.getRowNum() + ": " + e.getMessage());
                    continue; 
                }
            }

            // Save wote kwa mpigo kuokoa muda (Performance)
            if (!userList.isEmpty()) {
                userRepository.saveAll(userList);
            }

        } catch (Exception e) {
            e.printStackTrace();
            return "redirect:/admin/upload_page?error=upload_failed";
        }
        
        return "redirect:/admin/upload_page?success=registered";
    }

    private User admin(HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        return user != null && "ADMIN".equalsIgnoreCase(user.getRole()) ? user : null;
    }
    private String school(User user) { return user.getSchoolCode() == null || user.getSchoolCode().isBlank() ? "DEFAULT" : user.getSchoolCode(); }
    private String school(String code) { return code == null || code.isBlank() ? "DEFAULT" : code; }

    private void ensureCurriculumCatalog(String school) {
        for (CurriculumCatalog.Entry item : CurriculumCatalog.subjects()) {
            if (subjectRepository.findBySchoolCodeAndCode(school, item.code()).isEmpty()) {
                Subject subject = new Subject();
                subject.setCode(item.code()); subject.setName(item.name()); subject.setSchoolCode(school);
                subjectRepository.save(subject);
            }
        }
    }

    private void assignCoreSubjects(String school, String className) {
        CurriculumCatalog.subjects().stream().filter(CurriculumCatalog.Entry::core).forEach(item -> {
            ClassSubject link = classSubjectRepository.findBySchoolCodeAndClassNameAndSubjectCode(school, className, item.code())
                    .orElseGet(ClassSubject::new);
            link.setSchoolCode(school); link.setClassName(className); link.setSubjectCode(item.code()); link.setActive(true);
            classSubjectRepository.save(link);
        });
    }

    private void setClassIfValid(User user, String className, String school) {
        if (className != null && !className.isBlank() && schoolClassRepository.findBySchoolCodeAndName(school, className.trim()).isPresent()) {
            user.setClassName(className.trim());
        }
    }

    private String cellString(Cell cell) {
        if (cell == null || cell.getCellType() == CellType.BLANK) return "";
        DataFormatter formatter = new DataFormatter();
        return formatter.formatCellValue(cell).trim();
    }
}
