package com.amatuer3.demo.controller;

import com.amatuer3.demo.Repository.SchoolClassRepository;
import com.amatuer3.demo.Repository.UserRepository;
import com.amatuer3.demo.model.SchoolClass;
import com.amatuer3.demo.model.User;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class TeacherPortalController {
    private final UserRepository userRepository;
    private final SchoolClassRepository classRepository;

    public TeacherPortalController(UserRepository userRepository, SchoolClassRepository classRepository) {
        this.userRepository = userRepository;
        this.classRepository = classRepository;
    }

    @GetMapping("/teacher/students")
    public String students(HttpSession session, Model model) {
        User teacher = teacher(session);
        if (teacher == null) return "redirect:/";
        String school = school(teacher);
        SchoolClass clazz = assignedClass(teacher, school);
        model.addAttribute("currentUser", teacher);
        model.addAttribute("teacherClass", clazz);
        model.addAttribute("students", clazz == null ? java.util.List.of() : userRepository.findBySchoolCodeAndClassNameAndRoleOrderByFirstNameAsc(school, clazz.getName(), "STUDENT"));
        return "teacher_students";
    }

    private User teacher(HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        return user != null && "TEACHER".equalsIgnoreCase(user.getRole()) ? user : null;
    }
    private String school(User user) { return user.getSchoolCode() == null || user.getSchoolCode().isBlank() ? "DEFAULT" : user.getSchoolCode(); }
    private SchoolClass assignedClass(User teacher, String school) {
        if (teacher.getClassName() != null && !teacher.getClassName().isBlank()) {
            SchoolClass direct = classRepository.findBySchoolCodeAndName(school, teacher.getClassName().trim()).orElse(null);
            if (direct != null) return direct;
        }
        return classRepository.findBySchoolCodeAndTeacherUsernameAndActiveTrue(school, teacher.getUsername()).orElse(null);
    }
}
