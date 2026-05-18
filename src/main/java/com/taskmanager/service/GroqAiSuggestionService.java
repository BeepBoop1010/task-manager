package com.taskmanager.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmanager.dto.TaskResponse;
import com.taskmanager.exception.GroqApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.LocalDate;
import java.util.List;

@Service
public class GroqAiSuggestionService implements AiSuggestionService {

    /**
     * System prompt instructs the model to respond with a strict JSON schema.
     * Today's date is injected at call time so relative dates ("Friday", "next week")
     * resolve correctly without needing any extra tool calls.
     */
    private static final String SYSTEM_PROMPT_TEMPLATE = """
            You are a task management assistant. Parse the user's plain-English input and \
            return ONLY a valid JSON object — no markdown fences, no extra text — with \
            exactly these fields:
              "title":       a short, actionable task title (string, required)
              "description": a clear description of what needs to be done (string, required)
              "dueDate":     the due date in YYYY-MM-DD format, or null if not mentioned
              "priority":    urgency level — exactly one of: "LOW", "MEDIUM", "HIGH"
              "status":      always "TODO" for a newly suggested task
            Today's date is %s. Use it to resolve relative dates such as "Friday" or "next week".
            """;

    @Value("${groq.api.url}")
    private String apiUrl;

    @Value("${groq.model}")
    private String model;

    private final RestClient groqRestClient;
    private final ObjectMapper objectMapper;

    public GroqAiSuggestionService(RestClient groqRestClient, ObjectMapper objectMapper) {
        this.groqRestClient = groqRestClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public TaskResponse suggest(String userInput) {
        String systemMessage = SYSTEM_PROMPT_TEMPLATE.formatted(LocalDate.now());

        ChatRequest chatRequest = new ChatRequest(
                model,
                List.of(
                        new ChatMessage("system", systemMessage),
                        new ChatMessage("user", userInput)
                ),
                new ResponseFormat("json_object")
        );

        ChatResponse chatResponse;
        try {
            chatResponse = groqRestClient.post()
                    .uri(apiUrl)
                    .body(chatRequest)
                    .retrieve()
                    .body(ChatResponse.class);
        } catch (RestClientException ex) {
            throw new GroqApiException("Groq API call failed: " + ex.getMessage(), ex);
        }

        if (chatResponse == null
                || chatResponse.choices() == null
                || chatResponse.choices().isEmpty()) {
            throw new GroqApiException("Groq returned an empty or malformed response");
        }

        String content = chatResponse.choices().get(0).message().content();
        return parseTaskResponse(stripMarkdownFences(content));
    }

    private TaskResponse parseTaskResponse(String json) {
        try {
            return objectMapper.readValue(json, TaskResponse.class);
        } catch (JsonProcessingException ex) {
            throw new GroqApiException(
                    "Could not parse Groq response into a task — the model returned unexpected JSON: "
                    + ex.getOriginalMessage(), ex);
        }
    }

    /**
     * Some models prepend ```json ... ``` fences even when instructed not to.
     * Strip them defensively so Jackson always receives bare JSON.
     */
    private String stripMarkdownFences(String content) {
        if (content == null) return "";
        String trimmed = content.strip();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```[a-zA-Z]*\\s*", "");
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.lastIndexOf("```")).strip();
            }
        }
        return trimmed;
    }

    // ── Groq API request / response types ────────────────────────────────────
    // Private records keep the Groq wire format self-contained in this class.

    private record ChatRequest(
            String model,
            List<ChatMessage> messages,
            @JsonProperty("response_format") ResponseFormat responseFormat
    ) {}

    private record ChatMessage(String role, String content) {}

    private record ResponseFormat(String type) {}

    private record ChatResponse(List<Choice> choices) {}

    private record Choice(ChatMessage message) {}
}
