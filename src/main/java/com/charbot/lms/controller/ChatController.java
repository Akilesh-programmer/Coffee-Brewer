package com.charbot.lms.controller;

import com.charbot.lms.dto.ChatRequest;
import com.charbot.lms.service.ChatService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController @RequestMapping("/api/chat")
public class ChatController {
    private final ChatService chat;
    public ChatController(ChatService chat) { this.chat = chat; }
    @PostMapping(value = {"", "/stream"}, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatRequest request) { return chat.stream(request); }
    @PostMapping("/stop") public Map<String,Boolean> stop(@RequestBody Map<String,String> body) { return Map.of("stopped", chat.stop(body.get("generationId"))); }
}
