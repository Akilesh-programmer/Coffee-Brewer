package com.charbot.lms.service;

import com.charbot.lms.entity.AppSettings;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;

@Service
public class LMStudioService {
    private final SettingsService settings;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    public LMStudioService(SettingsService settings, ObjectMapper json) { this.settings = settings; this.json = json; }
    private String base() { return settings.get().lmStudioUrl.replaceAll("/$", ""); }
    public List<String> models() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(base() + "/models")).timeout(Duration.ofSeconds(5)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new IllegalStateException("LM Studio returned HTTP " + response.statusCode());
            List<String> ids = new ArrayList<>();
            for (JsonNode node : json.readTree(response.body()).path("data")) if (node.path("id").isTextual()) ids.add(node.path("id").asText());
            return ids;
        } catch (Exception e) { throw new IllegalStateException("Cannot connect to LM Studio at " + base() + ": " + e.getMessage(), e); }
    }
    public void validate(String modelId) {
        if (modelId == null || modelId.isBlank() || !models().contains(modelId)) throw new IllegalArgumentException("Selected model is unavailable in LM Studio. Refresh models and load it there.");
    }
    public record ContextInfo(int windowTokens, boolean loaded, String source) {}
    public ContextInfo contextInfo(String modelId, int configuredCap) {
        int fallback = Math.min(configuredCap, 4096);
        try {
            URI nativeUri = URI.create(base().replaceFirst("/v1$", "") + "/api/v1/models");
            HttpRequest request = HttpRequest.newBuilder(nativeUri).timeout(Duration.ofSeconds(5)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return new ContextInfo(fallback, false, "configured fallback");
            for (JsonNode model : json.readTree(response.body()).path("models")) {
                if (!modelId.equals(model.path("key").asText()) && !modelId.equals(model.path("id").asText())) continue;
                String type = model.path("type").asText();
                if ("embedding".equals(type)) throw new IllegalArgumentException("An embedding model cannot generate chat responses.");
                for (JsonNode instance : model.path("loaded_instances")) {
                    int loaded = instance.path("config").path("context_length").asInt(0);
                    if (loaded > 0) return new ContextInfo(Math.min(loaded, configuredCap), true, "loaded model");
                }
                int maximum = model.path("max_context_length").asInt(0);
                return new ContextInfo(maximum > 0 ? Math.min(maximum, fallback) : fallback, false, "unloaded model fallback");
            }
        } catch (IllegalArgumentException e) { throw e; }
        catch (Exception ignored) { /* OpenAI-compatible servers may not implement LM Studio's native endpoint. */ }
        return new ContextInfo(fallback, false, "configured fallback");
    }
    public void stream(String modelId, List<Map<String,String>> messages, Consumer<String> token, Consumer<InputStream> connected) throws Exception {
        stream(modelId, messages, settings.get().maxTokens, token, connected);
    }
    public void stream(String modelId, List<Map<String,String>> messages, int maxOutputTokens, Consumer<String> token, Consumer<InputStream> connected) throws Exception {
        AppSettings s = settings.get();
        byte[] body = json.writeValueAsBytes(Map.of("model", modelId, "messages", messages, "stream", true,
            "temperature", s.temperature, "max_tokens", maxOutputTokens));
        HttpRequest request = HttpRequest.newBuilder(URI.create(base() + "/chat/completions"))
            .timeout(Duration.ofMinutes(30)).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
        HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream input = response.body()) {
            connected.accept(input);
            if (response.statusCode() != 200) throw new IllegalStateException("LM Studio returned HTTP " + response.statusCode() + ": " + new String(input.readAllBytes(), StandardCharsets.UTF_8));
            BufferedReader lines = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            String line;
            boolean done = false;
            while ((line = lines.readLine()) != null) {
                if (!line.startsWith("data: ")) continue;
                String data = line.substring(6);
                if (data.equals("[DONE]")) { done = true; break; }
                JsonNode event = json.readTree(data);
                String content = event.path("choices").path(0).path("delta").path("content").asText("");
                if (!content.isEmpty()) token.accept(content);
            }
            if (!done) throw new IllegalStateException("LM Studio closed the response before completion.");
        }
    }
    public String complete(String modelId, List<Map<String,String>> messages, int maxOutputTokens) throws Exception {
        byte[] body = json.writeValueAsBytes(Map.of("model", modelId, "messages", messages, "stream", false,
            "temperature", 0.2, "max_tokens", maxOutputTokens));
        HttpRequest request = HttpRequest.newBuilder(URI.create(base() + "/chat/completions"))
            .timeout(Duration.ofMinutes(5)).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("LM Studio memory compaction failed: HTTP " + response.statusCode() + ": " + response.body());
        String content = json.readTree(response.body()).path("choices").path(0).path("message").path("content").asText("");
        content = content.replaceFirst("(?s)^\\s*<think>.*?</(?:think|exit)>\\s*", "").strip();
        if (content.isBlank()) throw new IllegalStateException("LM Studio returned an empty memory summary. Increase the loaded context length.");
        return content;
    }
}
