package com.amatuer3.demo.service;

import com.amatuer3.demo.controller.ChatController.ChatMessage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

@Service
public class chat_services {

    @Value("${gemini.api.key:}")
    private String apiKey;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    private static final String MODEL = "gemini-2.0-flash";
    private static final String API_URL_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent?key=%s";

    public String getReply(String systemPrompt, List<ChatMessage> messages) {
        if (apiKey == null || apiKey.isBlank()) {
            return "AI chat isn't configured yet. Ask your administrator to set the GEMINI_API_KEY environment variable.";
        }
        if (messages == null || messages.isEmpty()) {
            return "Ask me anything about your results, attendance, or how to use the system.";
        }

        try {
            ObjectNode body = mapper.createObjectNode();

            ObjectNode systemInstruction = body.putObject("system_instruction");
            ArrayNode systemParts = systemInstruction.putArray("parts");
            systemParts.addObject().put("text", systemPrompt);

            ArrayNode contents = body.putArray("contents");
            int start = Math.max(0, messages.size() - 10);
            for (ChatMessage m : messages.subList(start, messages.size())) {
                ObjectNode turn = contents.addObject();
                String geminiRole = "assistant".equalsIgnoreCase(m.getRole()) ? "model" : "user";
                turn.put("role", geminiRole);
                ArrayNode parts = turn.putArray("parts");
                parts.addObject().put("text", m.getContent());
            }

            String url = String.format(API_URL_TEMPLATE, MODEL, apiKey);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                return "Sorry, the AI assistant is temporarily unavailable (error " + response.statusCode() + ").";
            }

            JsonNode root = mapper.readTree(response.body());
            JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");

            return textNode.isMissingNode() || textNode.asText().isBlank()
                    ? "Sorry, I couldn't generate a response."
                    : textNode.asText();

        } catch (Exception e) {
            return "Sorry, something went wrong reaching the AI assistant. Please try again.";
        }
    }
}