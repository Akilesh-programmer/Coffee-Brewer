package com.charbot.lms.service;

import com.charbot.lms.entity.Conversation;
import com.charbot.lms.repository.ConversationRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ConversationService {
    private final ConversationRepository repository;
    public ConversationService(ConversationRepository repository) { this.repository = repository; }
    public List<Conversation> all() { return repository.findAllByOrderByUpdatedAtDesc(); }
    public Conversation get(String id) { return repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Conversation not found.")); }
    public Conversation create(String modelId) { Conversation c = new Conversation(); c.modelId = modelId; return repository.save(c); }
    public Conversation save(Conversation c) { c.updatedAt = Instant.now(); return repository.save(c); }
    public Conversation update(String id, String title, String modelId) {
        Conversation c = get(id);
        if (title != null) { if (title.isBlank()) throw new IllegalArgumentException("Title cannot be empty."); c.title = title.strip(); }
        if (modelId != null) c.modelId = modelId;
        return save(c);
    }
    public void delete(String id) { repository.delete(get(id)); }
}
