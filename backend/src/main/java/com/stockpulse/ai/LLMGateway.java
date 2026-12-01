package com.stockpulse.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockpulse.exception.LLMIntegrationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Provider-specific HTTP gateway for Gemini, Groq, and Ollama.
 * Reads credentials strictly from environment-backed properties.
 */
@Component
public class LLMGateway {

    private static final Logger log = LoggerFactory.getLogger(LLMGateway.class);

    private final String provider;
    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final RestClient http;
    private final ObjectMapper objectMapper;

    public LLMGateway(
            @Value("${llm.provider:gemini}") String provider,
            @Value("${llm.api-key:}") String apiKey,
            @Value("${llm.model:gemini-2.5-flash}") String model,
            @Value("${llm.base-url:https://generativelanguage.googleapis.com}") String baseUrl,
            @Value("${llm.timeout-seconds:15}") int timeoutSeconds,
            ObjectMapper objectMapper) {
        this.provider = provider;
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = model;
        this.baseUrl = baseUrl;
        this.objectMapper = objectMapper;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    public String callLLM(String prompt) {
        if (provider == null || provider.isBlank()) {
            throw new LLMIntegrationException("LLM provider is not configured");
        }
        return switch (provider.toLowerCase()) {
            case "gemini" -> callGemini(prompt);
            case "groq" -> callOpenAICompatible(prompt, baseUrl + "/openai/v1/chat/completions", true);
            case "ollama" -> callOpenAICompatible(prompt, baseUrl + "/v1/chat/completions", false);
            default -> throw new LLMIntegrationException("Unknown LLM provider: " + provider);
        };
    }

    public boolean isApiKeyConfigured() {
        if ("ollama".equalsIgnoreCase(provider)) {
            return true;
        }
        return apiKey != null && !apiKey.isBlank();
    }

    public String getProvider() {
        return provider;
    }

    public String getModel() {
        return model;
    }

    private String callGemini(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new LLMIntegrationException("LLM_API_KEY is not configured for Gemini provider");
        }
        String url = String.format("%s/v1beta/models/%s:generateContent?key=%s", baseUrl, model, apiKey);

        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", prompt))
                )),
                "generationConfig", Map.of(
                        "temperature", 0.2,
                        "responseMimeType", "application/json"
                )
        );

        try {
            String responseJson = executePost(url, body, null, "Gemini API");
            JsonNode root = objectMapper.readTree(responseJson);
            JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
            if (textNode.isMissingNode() || textNode.asText().isBlank()) {
                throw new LLMIntegrationException("Gemini response missing text candidate: " + responseJson);
            }
            return textNode.asText();
        } catch (LLMIntegrationException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Gemini API call failed: {}", ex.getMessage());
            throw new LLMIntegrationException("Gemini API request failed: " + ex.getMessage(), ex);
        }
    }

    private String callOpenAICompatible(String prompt, String url, boolean requireKey) {
        if (requireKey && (apiKey == null || apiKey.isBlank())) {
            throw new LLMIntegrationException("LLM_API_KEY is not configured for provider " + provider);
        }

        Map<String, Object> body = Map.of(
                "model", model,
                "temperature", 0.2,
                "messages", List.of(
                        Map.of("role", "system", "content", "You are a retail merchandising and inventory pricing advisor. Respond with valid JSON only."),
                        Map.of("role", "user", "content", prompt)
                )
        );

        try {
            String responseJson = executePost(url, body, apiKey, provider + " API");
            JsonNode root = objectMapper.readTree(responseJson);
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode() || contentNode.asText().isBlank()) {
                throw new LLMIntegrationException("LLM response missing message content");
            }
            return contentNode.asText();
        } catch (LLMIntegrationException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("{} API call failed: {}", provider, ex.getMessage());
            throw new LLMIntegrationException(provider + " API request failed: " + ex.getMessage(), ex);
        }
    }

    private String executePost(String url, Map<String, Object> body, String bearerToken, String label) {
        RestClient.RequestBodySpec request = http.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON);

        if (bearerToken != null && !bearerToken.isBlank()) {
            request = request.header("Authorization", "Bearer " + bearerToken);
        }

        return request.body(body).exchange((req, res) -> {
            byte[] rawBytes = res.getBody().readAllBytes();
            String payload = new String(rawBytes, StandardCharsets.UTF_8);
            if (res.getStatusCode().isError()) {
                String msg = String.format(
                        "%s HTTP %d (%s): %s",
                        label,
                        res.getStatusCode().value(),
                        res.getHeaders().getContentType(),
                        payload.length() > 400 ? payload.substring(0, 400) : payload);
                log.warn(msg);
                throw new LLMIntegrationException(msg);
            }
            if (payload.isBlank()) {
                throw new LLMIntegrationException("Empty response from " + label);
            }
            return payload;
        });
    }
}
