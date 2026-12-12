package com.charbot.lms.controller;

import com.charbot.lms.service.ModelService;
import com.charbot.lms.service.LMStudioService;
import com.charbot.lms.service.SettingsService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController @RequestMapping("/api/models")
public class ModelController {
    private final ModelService models;
    private final LMStudioService lm;
    private final SettingsService settings;
    public ModelController(ModelService models, LMStudioService lm, SettingsService settings) { this.models = models; this.lm = lm; this.settings = settings; }
    @GetMapping public Map<String,Object> all() { return Map.of("models", models.all()); }
    @GetMapping("/status") public Map<String,Object> status() { return models.status(); }
    @GetMapping("/context") public LMStudioService.ContextInfo context(@org.springframework.web.bind.annotation.RequestParam String modelId) {
        lm.validate(modelId);
        return lm.contextInfo(modelId, settings.get().contextWindowTokens);
    }
}
