package com.amatuer3.demo.controller;

import com.amatuer3.demo.model.User;
import com.amatuer3.demo.model.Subject;
import com.amatuer3.demo.Repository.SubjectRepository;
import com.amatuer3.demo.Repository.SchoolClassRepository;
import com.amatuer3.demo.service.ChatService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/chat")
public class chat_controller {

    @Autowired
    private ChatService chatService;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private SchoolClassRepository schoolClassRepository;

    @PostMapping
    public ResponseEntity<Map<String, String>> chat(@RequestBody ChatRequest request, HttpSession session) {
        User user = (User) session.getAttribute("loggedInUser");

        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("reply", "Session expired. Please log in again."));
        }

        // Role-aware system prompt so the assistant behaves differently for admins vs students
        String role = user.getRole() != null ? user.getRole().toUpperCase() : "STUDENT";
        String systemPrompt;

        if ("ADMIN".equals(role)) {
            String school = user.getSchoolCode() == null ? "DEFAULT" : user.getSchoolCode();
            String commandResult = executeAdminCommand(request.getMessages(), school);
            if (commandResult != null) {
                return ResponseEntity.ok(Map.of("reply", commandResult));
            }
            systemPrompt = "You are the AI assistant inside a school Attendance & Results management system, " +
                    "helping an ADMIN user named " + user.getFirstName() + ". " +
                    "You can explain how to use the system (uploading results, managing attendance, registering students), " +
                    "answer general school-administration questions, and help draft messages to parents/students. " +
                    "The current school has " + subjectRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school).size() +
                    " active subjects and " + schoolClassRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school).size() + " active classes. " +
                    "Never invent student records and never ask for passwords or API keys. " +
                    "Keep answers concise and practical.";
        } else if ("TEACHER".equals(role)) {
            String school = user.getSchoolCode() == null ? "DEFAULT" : user.getSchoolCode();
            String assignedClass = user.getClassName() == null || user.getClassName().isBlank() ? "haijapangiwa bado" : user.getClassName();
            systemPrompt = "You are a practical teaching assistant inside a Tanzanian secondary-school system, " +
                    "helping teacher " + user.getFirstName() + " who is assigned to class " + assignedClass + ". " +
                    "Explain attendance, class rosters, subject assignments and results entry. " +
                    "Never reveal credentials or private records and never claim to have saved data unless the system confirms it. " +
                    "Keep answers concise, clear and usable in Swahili or English.";
        } else {
            systemPrompt = "You are a friendly study-support AI assistant inside a school system, " +
                    "helping a STUDENT named " + user.getFirstName() + ". " +
                    "You can explain how to use the system (viewing results, checking attendance, updating profile), " +
                    "help with general study questions and exam prep, and encourage good study habits. " +
                    "You do not reveal private records or credentials. " +
                    "Keep answers concise, encouraging, and age-appropriate.";
        }

        String reply = chatService.getReply(systemPrompt, request.getMessages());
        return ResponseEntity.ok(Map.of("reply", reply));
    }

    /**
     * A deliberately small allow-list of admin actions. The AI never receives a
     * database write tool; only these explicit, validated commands can mutate data.
     */
    private String executeAdminCommand(List<ChatMessage> messages, String school) {
        if (messages == null || messages.isEmpty()) return null;
        String text = messages.get(messages.size() - 1).getContent();
        if (text == null) return null;
        String normalized = text.trim();
        if (normalized.toLowerCase().contains("orodha ya masomo") || normalized.toLowerCase().contains("list subjects")) {
            List<String> names = subjectRepository.findBySchoolCodeAndActiveTrueOrderByNameAsc(school).stream()
                    .map(s -> s.getCode() + " — " + s.getName()).toList();
            return names.isEmpty() ? "Bado hakuna masomo yaliyosajiliwa." : "Masomo yaliyopo: " + String.join(", ", names);
        }
        Matcher subject = Pattern.compile("(?i)^ongeza\\s+somo\\s+([a-z0-9_-]+)\\s*[:=-]\\s*(.{2,120})$").matcher(normalized);
        if (subject.matches()) {
            String code = subject.group(1).toUpperCase();
            if (subjectRepository.findBySchoolCodeAndCode(school, code).isPresent()) return "Somo " + code + " tayari lipo.";
            Subject item = new Subject(); item.setCode(code); item.setName(subject.group(2).trim()); item.setSchoolCode(school);
            subjectRepository.save(item);
            return "Nimeongeza somo " + code + " — " + item.getName() + ".";
        }
        Matcher clazz = Pattern.compile("(?i)^ongeza\\s+darasa\\s+(.{2,80})$").matcher(normalized);
        if (clazz.matches()) {
            String name = clazz.group(1).trim();
            if (schoolClassRepository.findBySchoolCodeAndName(school, name).isPresent()) return "Darasa " + name + " tayari lipo.";
            com.amatuer3.demo.model.SchoolClass item = new com.amatuer3.demo.model.SchoolClass();
            item.setName(name); item.setSchoolCode(school); schoolClassRepository.save(item);
            return "Nimeongeza darasa " + name + ".";
        }
        return null;
    }

    public static class ChatRequest {
        private List<ChatMessage> messages;
        public List<ChatMessage> getMessages() { return messages; }
        public void setMessages(List<ChatMessage> messages) { this.messages = messages; }
    }

    public static class ChatMessage {
        private String role;    // "user" or "assistant"
        private String content;
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
    }
}
