package com.amatuer3.demo.controller;

import com.amatuer3.demo.Repository.ResultRepository;
import com.amatuer3.demo.Repository.SchoolClassRepository;
import com.amatuer3.demo.Repository.SubjectRepository;
import com.amatuer3.demo.Repository.UserRepository;
import com.amatuer3.demo.Repository.AttendanceRepository;
import com.amatuer3.demo.Repository.ClassSubjectRepository;
import com.amatuer3.demo.model.ClassSubject;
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
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class TeacherController {
    private final ResultRepository resultRepository;
    private final SubjectRepository subjectRepository;
    private final SchoolClassRepository classRepository;
    private final UserRepository userRepository;
    private final ClassSubjectRepository classSubjectRepository;
    private final AttendanceRepository attendanceRepository;

    public TeacherController(ResultRepository resultRepository, SubjectRepository subjectRepository,
                             SchoolClassRepository classRepository, UserRepository userRepository,
                             ClassSubjectRepository classSubjectRepository, AttendanceRepository attendanceRepository) {
        this.resultRepository = resultRepository;
        this.subjectRepository = subjectRepository;
        this.classRepository = classRepository;
        this.userRepository = userRepository;
        this.classSubjectRepository = classSubjectRepository;
        this.attendanceRepository = attendanceRepository;
    }

    @GetMapping("/teacher/results/new")
    public String form(HttpSession session, Model model) {
        User teacher = teacher(session);
        if (teacher == null) return "redirect:/";
        String school = school(teacher);
        SchoolClass assignedClass = assignedClass(teacher, school);
        List<SchoolClass> classes = assignedClass == null ? List.of() : List.of(assignedClass);
        model.addAttribute("subjects", assignedSubjects(teacher, school, assignedClass));
        model.addAttribute("classes", classes);
        model.addAttribute("students", assignedClass == null ? List.of() : userRepository.findBySchoolCodeAndClassNameAndRoleOrderByFirstNameAsc(school, assignedClass.getName(), "STUDENT"));
        model.addAttribute("teacherClass", assignedClass);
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
        SchoolClass assignedClass = assignedClass(teacher, school);
        User student = userRepository.findByUsername(username.trim()).orElse(null);
        Subject subject = subjectRepository.findBySchoolCodeAndCode(school, subjectCode.trim().toUpperCase()).orElse(null);
        SchoolClass clazz = classRepository.findBySchoolCodeAndName(school, className.trim()).orElse(null);
        if (student == null || !"STUDENT".equalsIgnoreCase(student.getRole()) || subject == null || clazz == null
                || assignedClass == null || !assignedClass.getName().equals(clazz.getName())
                || !assignedClass.getName().equals(student.getClassName()) || !school.equals(school(student))
                || !isAssignedSubject(teacher, assignedClass, subject.getCode()) || marks < 0 || marks > 100 || examType.isBlank()) {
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

    private SchoolClass assignedClass(User teacher, String school) {
        if (teacher.getClassName() != null && !teacher.getClassName().isBlank()) {
            SchoolClass direct = classRepository.findBySchoolCodeAndName(school, teacher.getClassName().trim()).orElse(null);
            if (direct != null) return direct;
        }
        return classRepository.findBySchoolCodeAndTeacherUsernameAndActiveTrue(school, teacher.getUsername()).orElse(null);
    }

    private List<Subject> assignedSubjects(User teacher, String school, SchoolClass clazz) {
        if (clazz == null || classSubjectRepository == null) return List.of();
        List<ClassSubject> links = classSubjectRepository.findBySchoolCodeAndClassNameAndActiveTrueOrderBySubjectCodeAsc(school, clazz.getName());
        if (links.isEmpty()) return subjectRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school);
        return links.stream().map(link -> subjectRepository.findBySchoolCodeAndCode(school, link.getSubjectCode()).orElse(null))
                .filter(java.util.Objects::nonNull).collect(Collectors.toList());
    }

    private boolean isAssignedSubject(User teacher, SchoolClass clazz, String subjectCode) {
        return assignedSubjects(teacher, school(teacher), clazz).stream().anyMatch(s -> s.getCode().equalsIgnoreCase(subjectCode));
    }
}
