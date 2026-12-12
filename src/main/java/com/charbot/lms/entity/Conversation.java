package com.charbot.lms.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("conversations")
public class Conversation {
    @Id public String id;
    public String title = "New chat";
    public String modelId;
    public Instant createdAt = Instant.now();
    public Instant updatedAt = Instant.now();
    public List<Message> messages = new ArrayList<>();
    public String memorySummary;
    public String compactedThroughMessageId;

    public static class Message {
        public String id;
        public String role;
        public String content;
        public String modelId;
        public Instant createdAt;
        public Message() {}
        public Message(String role, String content, String modelId) {
            this.id = java.util.UUID.randomUUID().toString(); this.role = role;
            this.content = content; this.modelId = modelId; this.createdAt = Instant.now();
        }
    }
}
