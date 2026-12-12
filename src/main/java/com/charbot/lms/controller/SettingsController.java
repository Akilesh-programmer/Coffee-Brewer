package com.charbot.lms.controller;

import com.charbot.lms.entity.AppSettings;
import com.charbot.lms.service.SettingsService;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/settings")
public class SettingsController {
    private final SettingsService settings;
    public SettingsController(SettingsService settings) { this.settings = settings; }
    @GetMapping public AppSettings get() { return settings.get(); }
    @PutMapping public AppSettings update(@RequestBody AppSettings input) { return settings.update(input); }
}
