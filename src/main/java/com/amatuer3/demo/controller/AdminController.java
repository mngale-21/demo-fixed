package com.amatuer3.demo.controller;

import com.amatuer3.demo.model.User;
import com.amatuer3.demo.model.Subject;
import com.amatuer3.demo.model.SchoolClass;
import com.amatuer3.demo.Repository.UserRepository;
import com.amatuer3.demo.Repository.SubjectRepository;
import com.amatuer3.demo.Repository.SchoolClassRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.ui.Model;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Controller
public class AdminController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private SchoolClassRepository schoolClassRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @GetMapping("/admin/subjects")
    public String subjectManagement(HttpSession session, Model model) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        model.addAttribute("subjects", subjectRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school));
        model.addAttribute("classes", schoolClassRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school));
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
                              HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        String school = school(admin);
        if (!name.isBlank() && schoolClassRepository.findBySchoolCodeAndName(school, name.trim()).isEmpty()) {
            SchoolClass clazz = new SchoolClass(); clazz.setName(name.trim()); clazz.setLevel(level.trim()); clazz.setSchoolCode(school);
            schoolClassRepository.save(clazz);
        }
        return "redirect:/admin/subjects";
    }

    @PostMapping("/admin/teachers")
    public String createTeacher(@RequestParam String username, @RequestParam String firstName,
                                @RequestParam(required = false, defaultValue = "") String middleName,
                                @RequestParam(required = false, defaultValue = "") String lastName,
                                @RequestParam String email, @RequestParam String password,
                                HttpSession session) {
        User admin = admin(session);
        if (admin == null) return "redirect:/";
        if (password.length() < 8 || userRepository.findByUsername(username.trim()).isPresent()
                || userRepository.findByEmail(email.trim().toLowerCase()).isPresent()) {
            return "redirect:/admin/subjects?error=teacher";
        }
        User teacher = new User();
        teacher.setUsername(username.trim()); teacher.setFirstName(firstName.trim());
        teacher.setMiddleName(middleName.trim()); teacher.setLastName(lastName.trim());
        teacher.setEmail(email.trim().toLowerCase()); teacher.setPassword(passwordEncoder.encode(password));
        teacher.setRole("TEACHER"); teacher.setSchoolCode(school(admin));
        userRepository.save(teacher);
        return "redirect:/admin/subjects?success=teacher";
    }

    // 1. NJIA YA KUFUNGUA UKURASA WA UPLOAD
    @GetMapping("/admin/upload_page")
    public String showNewStudentPage(HttpSession session) {
        if (admin(session) == null) return "redirect:/";
        return "new"; // Inatafuta templates/new.html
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

                    String regNo = row.getCell(0).getStringCellValue().trim();
                    String fName = (row.getCell(1) != null) ? row.getCell(1).getStringCellValue().trim() : "";
                    String mName = row.getCell(2).getStringCellValue().trim(); 
                    String sName = (row.getCell(3) != null) ? row.getCell(3).getStringCellValue().trim() : "";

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
                        userList.add(user);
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
}
