package com.charbot.lms.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class AppSettings {
    @Id public Long id = 1L;
    public String defaultModelId;
    public String theme = "dark";
    public String lmStudioUrl;
    public Double temperature = 0.7;
    public Integer maxTokens = 2048;
    public Integer contextWindowTokens = 32768;
    @jakarta.persistence.Column(length = 10000)
    public String systemPrompt = "";
}
