package com.amatuer3.demo.controller;

import com.amatuer3.demo.Repository.ResultRepository;
import com.amatuer3.demo.Repository.SchoolClassRepository;
import com.amatuer3.demo.Repository.SubjectRepository;
import com.amatuer3.demo.Repository.UserRepository;
import com.amatuer3.demo.model.Result;
import com.amatuer3.demo.model.SchoolClass;
import com.amatuer3.demo.model.Subject;
import com.amatuer3.demo.model.User;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class TeacherController {
    private final ResultRepository resultRepository;
    private final SubjectRepository subjectRepository;
    private final SchoolClassRepository classRepository;
    private final UserRepository userRepository;

    public TeacherController(ResultRepository resultRepository, SubjectRepository subjectRepository,
                             SchoolClassRepository classRepository, UserRepository userRepository) {
        this.resultRepository = resultRepository;
        this.subjectRepository = subjectRepository;
        this.classRepository = classRepository;
        this.userRepository = userRepository;
    }

    @GetMapping("/teacher/results/new")
    public String form(HttpSession session, Model model) {
        User teacher = teacher(session);
        if (teacher == null) return "redirect:/";
        String school = school(teacher);
        model.addAttribute("subjects", subjectRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school));
        model.addAttribute("classes", classRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school));
        model.addAttribute("currentUser", teacher);
        return "teacher_results";
    }

    @PostMapping("/teacher/results")
    public String saveResult(@RequestParam String username, @RequestParam String subjectCode,
                             @RequestParam String className, @RequestParam String examType,
                             @RequestParam int marks, HttpSession session, Model model) {
        User teacher = teacher(session);
        if (teacher == null) return "redirect:/";
        String school = school(teacher);
        User student = userRepository.findByUsername(username.trim()).orElse(null);
        Subject subject = subjectRepository.findBySchoolCodeAndCode(school, subjectCode.trim().toUpperCase()).orElse(null);
        SchoolClass clazz = classRepository.findBySchoolCodeAndName(school, className.trim()).orElse(null);
        if (student == null || !"STUDENT".equalsIgnoreCase(student.getRole()) || subject == null || clazz == null
                || !school.equals(school(student)) || marks < 0 || marks > 100 || examType.isBlank()) {
            model.addAttribute("error", "Mwanafunzi, somo, darasa au alama si sahihi.");
            return form(session, model);
        }
        Result result = new Result();
        result.setUsername(student.getUsername()); result.setCourseName(subject.getName());
        result.setSubjectCode(subject.getCode()); result.setClassName(clazz.getName());
        result.setExamType(examType.trim().toUpperCase()); result.setMarks(marks);
        result.setTeacherUsername(teacher.getUsername()); result.setSchoolCode(school);
        result.setGrade(grade(marks));
        resultRepository.save(result);
        return "redirect:/teacher_dashboard?success=result";
    }

    private User teacher(HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");
        return user != null && "TEACHER".equalsIgnoreCase(user.getRole()) ? user : null;
    }
    private String school(User user) { return user.getSchoolCode() == null || user.getSchoolCode().isBlank() ? "DEFAULT" : user.getSchoolCode(); }
    private String grade(int marks) { return marks >= 75 ? "A" : marks >= 65 ? "B" : marks >= 45 ? "C" : marks >= 30 ? "D" : "F"; }
}
