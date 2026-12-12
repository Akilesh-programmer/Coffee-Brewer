package com.charbot.lms.service;

import com.charbot.lms.entity.AppSettings;
import com.charbot.lms.repository.SettingsRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SettingsService {
    private final SettingsRepository repository;
    private final String configuredUrl;
    public SettingsService(SettingsRepository repository, @Value("${lmstudio.url}") String configuredUrl) {
        this.repository = repository; this.configuredUrl = configuredUrl;
    }
    public AppSettings get() {
        AppSettings s = repository.findById(1L).orElseGet(() -> {
            AppSettings created = new AppSettings(); created.lmStudioUrl = configuredUrl; return repository.save(created);
        });
        if (s.contextWindowTokens == null) { s.contextWindowTokens = 32768; return repository.save(s); }
        return s;
    }
    public AppSettings update(AppSettings input) {
        AppSettings s = get();
        if (input.defaultModelId != null) s.defaultModelId = input.defaultModelId;
        if (input.theme != null && (input.theme.equals("dark") || input.theme.equals("light"))) s.theme = input.theme;
        if (input.lmStudioUrl != null) {
            if (!input.lmStudioUrl.matches("https?://(localhost|127\\.0\\.0\\.1|\\[::1\\])(:[0-9]+)?(/v1)?/?"))
                throw new IllegalArgumentException("LM Studio URL must use localhost.");
            s.lmStudioUrl = input.lmStudioUrl.replaceAll("/$", "");
        }
        if (input.temperature != null) {
            if (input.temperature < 0 || input.temperature > 2) throw new IllegalArgumentException("Temperature must be between 0 and 2.");
            s.temperature = input.temperature;
        }
        if (input.maxTokens != null) {
            if (input.maxTokens < 1 || input.maxTokens > 32768) throw new IllegalArgumentException("Maximum tokens must be between 1 and 32768.");
            s.maxTokens = input.maxTokens;
        }
        if (input.contextWindowTokens != null) {
            if (input.contextWindowTokens < 1024 || input.contextWindowTokens > 262144)
                throw new IllegalArgumentException("Context window must be between 1024 and 262144 tokens.");
            s.contextWindowTokens = input.contextWindowTokens;
        }
        if (input.systemPrompt != null) s.systemPrompt = input.systemPrompt;
        return repository.save(s);
    }
}
