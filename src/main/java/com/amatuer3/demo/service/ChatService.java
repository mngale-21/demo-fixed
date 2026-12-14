package com.amatuer3.demo.service;

import com.amatuer3.demo.controller.chat_controller.ChatMessage;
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

/** Small, stateless Gemini adapter. Secrets are read only from environment/config. */
@Service
public class ChatService {
    @Value("${gemini.api.key:}")
    private String apiKey;

    @Value("${gemini.model:gemini-2.5-flash}")
    private String model;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    public String getReply(String systemPrompt, List<ChatMessage> messages) {
        if (apiKey == null || apiKey.isBlank()) {
            return "Msaidizi wa AI hayupo kwa sasa. Tafadhali endelea kutumia huduma za mfumo au wasiliana na msimamizi.";
        }
        if (messages == null || messages.isEmpty()) {
            return "Uliza kuhusu masomo, madarasa, matokeo, mahudhurio au namna ya kutumia mfumo.";
        }
        try {
            ObjectNode body = mapper.createObjectNode();
            ArrayNode systemParts = body.putObject("system_instruction").putArray("parts");
            systemParts.addObject().put("text", systemPrompt);
            ArrayNode contents = body.putArray("contents");
            int start = Math.max(0, messages.size() - 12);
            for (ChatMessage message : messages.subList(start, messages.size())) {
                ObjectNode turn = contents.addObject();
                turn.put("role", "assistant".equalsIgnoreCase(message.getRole()) ? "model" : "user");
                turn.putArray("parts").addObject().put("text", message.getContent());
            }
            String selectedModel = model == null || model.isBlank() ? "gemini-2.5-flash" : model.trim();
            if (selectedModel.startsWith("models/")) selectedModel = selectedModel.substring("models/".length());
            String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                    + selectedModel + ":generateContent";
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .timeout(Duration.ofSeconds(30))
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return "AI haipatikani kwa sasa (HTTP " + response.statusCode() + ").";
            }
            JsonNode text = mapper.readTree(response.body()).path("candidates").path(0)
                    .path("content").path("parts").path(0).path("text");
            return text.isMissingNode() || text.asText().isBlank()
                    ? "Sijaweza kupata jibu kwa sasa." : text.asText();
        } catch (Exception ignored) {
            return "Kuna tatizo la kuwasiliana na AI. Jaribu tena baadaye.";
        }
    }
}
