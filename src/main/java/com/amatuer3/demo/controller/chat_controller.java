package com.amatuer3.demo.controller;

import com.amatuer3.demo.model.User;
import com.amatuer3.demo.service.ChatService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class chat_controller {

    @Autowired
    private ChatService chatService;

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
            systemPrompt = "You are the AI assistant inside a school Attendance & Results management system, " +
                    "helping an ADMIN user named " + user.getFirstName() + ". " +
                    "You can explain how to use the system (uploading results, managing attendance, registering students), " +
                    "answer general school-administration questions, and help draft messages to parents/students. " +
                    "You do not have direct access to the database, so if asked for specific student records, " +
                    "explain that live data lookup isn't wired in yet and point them to the right dashboard section. " +
                    "Keep answers concise and practical.";
        } else {
            systemPrompt = "You are a friendly study-support AI assistant inside a school system, " +
                    "helping a STUDENT named " + user.getFirstName() + ". " +
                    "You can explain how to use the system (viewing results, checking attendance, updating profile), " +
                    "help with general study questions and exam prep, and encourage good study habits. " +
                    "You do not have direct access to this student's grades or attendance unless they paste them in. " +
                    "Keep answers concise, encouraging, and age-appropriate.";
        }

        String reply = chatService.getReply(systemPrompt, request.getMessages());
        return ResponseEntity.ok(Map.of("reply", reply));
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