package com.demo.coffee;

import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/models")
public class ModelController {
    /** Groq also serves speech, TTS and safety models; they cannot write a recipe. */
    private static final List<String> NON_CHAT = List.of("whisper", "orpheus", "tts", "guard", "embed");

    private final RestClient client;
    private final String selected;

    public ModelController(RestClient.Builder builder,
                           @Value("${spring.ai.openai.base-url}") String base,
                           @Value("${spring.ai.openai.api-key}") String apiKey,
                           @Value("${spring.ai.openai.chat.options.model}") String selected) {
        this.client = builder.baseUrl(base).defaultHeader("Authorization", "Bearer " + apiKey).build();
        this.selected = selected;
    }

    @GetMapping
    public Models models() {
        try {
            ModelResponse response = client.get().uri("/models").retrieve().body(ModelResponse.class);
            List<String> ids = response == null || response.data() == null ? List.of() : response.data().stream()
                .map(Model::id)
                .filter(id -> id != null && NON_CHAT.stream().noneMatch(id.toLowerCase(Locale.ROOT)::contains))
                .sorted()
                .toList();
            return new Models(ids, selected);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Cannot reach the AI service. Check that GROQ_API_KEY is set correctly.");
        }
    }

    public record Models(List<String> models, String selected) {}
    public record ModelResponse(List<Model> data) {}
    public record Model(String id) {}
}
