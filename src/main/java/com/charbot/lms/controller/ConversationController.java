package com.charbot.lms.controller;

import com.charbot.lms.entity.Conversation;
import com.charbot.lms.service.ConversationService;
import com.charbot.lms.service.LMStudioService;
import com.charbot.lms.service.ContextService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/conversations")
public class ConversationController {
    private final ConversationService conversations;
    private final LMStudioService lm;
    private final ContextService context;
    public ConversationController(ConversationService conversations, LMStudioService lm, ContextService context) { this.conversations = conversations; this.lm = lm; this.context = context; }
    @GetMapping public List<Conversation> all() { return conversations.all(); }
    @GetMapping("/{id}") public Conversation get(@PathVariable String id) { return conversations.get(id); }
    @GetMapping("/{id}/context") public ContextService.ContextPreview context(@PathVariable String id, @org.springframework.web.bind.annotation.RequestParam String modelId) {
        lm.validate(modelId);
        return context.preview(conversations.get(id), modelId);
    }
    @PostMapping public Conversation create(@RequestBody(required = false) Update input) {
        if (input != null && input.modelId() != null) lm.validate(input.modelId());
        return conversations.create(input == null ? null : input.modelId());
    }
    @PutMapping("/{id}") public Conversation update(@PathVariable String id, @RequestBody Update input) {
        if (input.modelId() != null) lm.validate(input.modelId());
        return conversations.update(id, input.title(), input.modelId());
    }
    @DeleteMapping("/{id}") public void delete(@PathVariable String id) { conversations.delete(id); }
    public record Update(String title, String modelId) {}
}
