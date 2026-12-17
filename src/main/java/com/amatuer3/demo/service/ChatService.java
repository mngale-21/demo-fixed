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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Small, stateless Gemini adapter. Secrets are read only from environment/config. */
@Service
public class ChatService {
    @Value("${gemini.api.key:}")
    private String apiKey;

    @Value("${gemini.model:auto}")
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
            String requestBody = mapper.writeValueAsString(body);
            int lastStatus = 404;
            for (String selectedModel : candidateModels()) {
                String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                        + selectedModel + ":generateContent";
                HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                        .header("Content-Type", "application/json")
                        .header("x-goog-api-key", apiKey)
                        .timeout(Duration.ofSeconds(30))
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                lastStatus = response.statusCode();
                if (response.statusCode() == 404) continue; // retired/unavailable model; try the next listed model
                if (response.statusCode() != 200) {
                    return "AI haipatikani kwa sasa (HTTP " + response.statusCode() + ").";
                }
                JsonNode text = mapper.readTree(response.body()).path("candidates").path(0)
                        .path("content").path("parts").path(0).path("text");
                return text.isMissingNode() || text.asText().isBlank()
                        ? "Sijaweza kupata jibu kwa sasa." : text.asText();
            }
            return lastStatus == 404
                    ? "AI haipatikani kwa sasa. Gemini haina model ya text inayopatikana kwa API key hii."
                    : "AI haipatikani kwa sasa.";
        } catch (Exception ignored) {
            return "Kuna tatizo la kuwasiliana na AI. Jaribu tena baadaye.";
        }
    }

    /**
     * Gemini model IDs change over time. Discover models enabled for this key so
     * a retired value such as gemini-2.5-flash cannot leave the assistant stuck on
     * HTTP 404. The configured model is still preferred when it is available.
     */
    private List<String> candidateModels() {
        Set<String> candidates = new LinkedHashSet<>();
        String configured = model == null || model.isBlank() ? "" : model.trim();
        if (!configured.isBlank() && !"auto".equalsIgnoreCase(configured)) {
            candidates.add(stripModelPrefix(configured));
        }
        // Keep known low-latency text models as a fast path for keys that do not
        // expose the model-list endpoint, then append the models actually enabled.
        candidates.add("gemini-2.5-flash-lite");
        candidates.add("gemini-2.0-flash");
        candidates.add("gemini-1.5-flash");
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(
                            "https://generativelanguage.googleapis.com/v1beta/models"))
                    .header("x-goog-api-key", apiKey)
                    .timeout(Duration.ofSeconds(15))
                    .GET().build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                List<String> discovered = new ArrayList<>();
                for (JsonNode item : mapper.readTree(response.body()).path("models")) {
                    boolean canGenerate = false;
                    for (JsonNode method : item.path("supportedGenerationMethods")) {
                        if ("generateContent".equalsIgnoreCase(method.asText())) { canGenerate = true; break; }
                    }
                    String name = stripModelPrefix(item.path("name").asText());
                    if (canGenerate && !name.isBlank() && !isNonTextModel(name)) discovered.add(name);
                }
                discovered.sort(Comparator.comparingInt(this::modelPriority));
                candidates.addAll(discovered);
            }
        } catch (Exception ignored) {
            // The hard-coded fallbacks above still provide compatibility if listing is unavailable.
        }
        return new ArrayList<>(candidates);
    }

    private String stripModelPrefix(String value) {
        return value != null && value.startsWith("models/") ? value.substring("models/".length()) : value;
    }

    private boolean isNonTextModel(String name) {
        String lower = name.toLowerCase();
        return lower.contains("embedding") || lower.contains("image") || lower.contains("tts")
                || lower.contains("audio") || lower.contains("robotics");
    }

    private int modelPriority(String name) {
        String lower = name.toLowerCase();
        if (lower.contains("flash") && !lower.contains("preview")) return 0;
        if (lower.contains("flash")) return 1;
        if (lower.contains("pro")) return 2;
        return 3;
    }
}
