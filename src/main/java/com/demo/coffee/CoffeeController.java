package com.demo.coffee;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/coffee")
public class CoffeeController {
    private static final List<String> MOODS = List.of("Sleepy", "Happy", "Stressed", "Energetic", "Focused", "Cozy", "Adventurous");
    private final ChatClient chatClient;
    public CoffeeController(ChatClient.Builder builder) { this.chatClient = builder.build(); }

    @GetMapping("/options") public Options options() { return new Options(MOODS, List.of("Hot", "Cold", "Any")); }

    @PostMapping("/recommend")
    public Recommendation recommend(@Valid @RequestBody CoffeeRequest request) {
        String mood = request.mood().strip();
        String temperature = request.temperature().strip();
        if (MOODS.stream().noneMatch(mood::equalsIgnoreCase)) throw new IllegalArgumentException("Choose one of the available moods.");
        if (!List.of("hot", "cold", "any").contains(temperature.toLowerCase())) throw new IllegalArgumentException("Choose Hot, Cold, or Any.");
        String answer = chatClient.prompt()
            .system("""
                You are Coffee Barista, a funny, creative Bengaluru coffee expert.
                Recommend exactly one distinctive coffee drink matching the customer's mood and temperature preference.
                Make it personal, delicious, and naturally Bengaluru-inspired where suitable.
                Return readable Markdown: a bold drink name, playful introduction, ingredients, simple preparation steps,
                and one short reason it suits the mood. If temperature is Any, choose the best temperature for the mood.
                Keep it under 180 words. Do not claim medical benefits.
                """)
            .user("Customer mood: %s\nCoffee temperature preference: %s".formatted(mood, temperature))
            .call().content();
        if (answer == null || answer.isBlank()) throw new IllegalStateException("The barista returned an empty recommendation.");
        return new Recommendation(answer.strip(), mood, temperature);
    }

    public record Options(List<String> moods, List<String> temperatures) {}
    public record CoffeeRequest(@NotBlank String mood, @NotBlank String temperature) {}
    public record Recommendation(String recommendation, String mood, String temperature) {}
    @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse invalid(IllegalArgumentException exception) { return new ErrorResponse(exception.getMessage()); }
    @ExceptionHandler(Exception.class)
    public org.springframework.http.ResponseEntity<ErrorResponse> modelFailure(Exception exception) {
        exception.printStackTrace();
        StringBuilder all = new StringBuilder();
        for (Throwable t = exception; t != null; t = t.getCause()) all.append(t.getClass().getSimpleName()).append(": ").append(t.getMessage()).append(' ');
        String detail = all.toString().toLowerCase();
        if (detail.contains("429") || detail.contains("rate limit") || detail.contains("rate_limit"))
            return org.springframework.http.ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body(new ErrorResponse("Groq's free rate limit was reached. Please wait about a minute and try again."));
        if (detail.contains("401") || detail.contains("invalid api key") || detail.contains("invalid_api_key"))
            return org.springframework.http.ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(new ErrorResponse("Groq rejected the API key. Check GROQ_API_KEY in your environment settings."));
        Throwable root = exception;
        while (root.getCause() != null) root = root.getCause();
        String reason = root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
        if (reason.length() > 200) reason = reason.substring(0, 200) + "…";
        return org.springframework.http.ResponseEntity.status(HttpStatus.BAD_GATEWAY)
            .body(new ErrorResponse("The barista could not respond: " + reason));
    }
    public record ErrorResponse(String error) {}
}
