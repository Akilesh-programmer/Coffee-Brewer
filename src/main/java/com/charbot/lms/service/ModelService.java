package com.charbot.lms.service;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class ModelService {
    private final LMStudioService lm;
    public ModelService(LMStudioService lm) { this.lm = lm; }
    public List<String> all() { return lm.models(); }
    public Map<String,Object> status() {
        try { List<String> models = all(); return Map.of("connected", true, "modelCount", models.size()); }
        catch (Exception e) { return Map.of("connected", false, "error", e.getMessage()); }
    }
}
