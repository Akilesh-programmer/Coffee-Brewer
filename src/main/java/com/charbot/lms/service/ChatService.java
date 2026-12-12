package com.charbot.lms.service;

import com.charbot.lms.dto.ChatRequest;
import com.charbot.lms.entity.Conversation;
import com.charbot.lms.entity.Conversation.Message;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class ChatService {
    private final ConversationService conversations;
    private final LMStudioService lm;
    private final ContextService context;
    private final ObjectMapper json;
    private final ConcurrentHashMap<String,InputStream> active = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String,Thread> activeThreads = new ConcurrentHashMap<>();
    public ChatService(ConversationService conversations, LMStudioService lm, ContextService context, ObjectMapper json) {
        this.conversations = conversations; this.lm = lm; this.context = context; this.json = json;
    }
    public SseEmitter stream(ChatRequest request) {
        lm.validate(request.modelId());
        Conversation c = request.conversationId() == null || request.conversationId().isBlank()
            ? conversations.create(request.modelId()) : conversations.get(request.conversationId());
        if (request.regenerate()) {
            if (c.messages.size() < 2 || !"assistant".equals(c.messages.get(c.messages.size()-1).role)
                || !"user".equals(c.messages.get(c.messages.size()-2).role))
                throw new IllegalArgumentException("Only the latest response can be regenerated.");
            c.messages.remove(c.messages.size()-1);
            c.messages.remove(c.messages.size()-1);
        }
        c.modelId = request.modelId();
        c.messages.add(new Message("user", request.message().strip(), request.modelId()));
        if (c.messages.size() == 1) c.title = request.message().strip().replaceAll("\\s+", " ").substring(0, Math.min(55, request.message().strip().replaceAll("\\s+", " ").length()));
        conversations.save(c);
        String generationId = UUID.randomUUID().toString();
        SseEmitter emitter = new SseEmitter(3600000L);
        Thread.ofVirtual().start(() -> {
            activeThreads.put(generationId, Thread.currentThread());
            StringBuilder answer = new StringBuilder();
            try {
                send(emitter, "start", Map.of("conversationId", c.id, "generationId", generationId));
                ContextService.ContextPlan plan = context.prepare(c, request.modelId());
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Generation stopped");
                send(emitter, "context", Map.of(
                    "promptTokens", plan.promptTokens(), "windowTokens", plan.windowTokens(),
                    "maxOutputTokens", plan.maxOutputTokens(), "compacted", plan.compacted()));
                lm.stream(request.modelId(), plan.messages(), plan.maxOutputTokens(), piece -> {
                    answer.append(piece);
                    try { send(emitter, "token", Map.of("text", piece)); }
                    catch (Exception e) { throw new IllegalStateException("Browser disconnected", e); }
                }, input -> active.put(generationId, input));
                if (!answer.isEmpty()) { c.messages.add(new Message("assistant", answer.toString(), request.modelId())); conversations.save(c); }
                send(emitter, "done", Map.of("conversationId", c.id));
                emitter.complete();
            } catch (Exception e) {
                try { send(emitter, "error", Map.of("error", e.getMessage() == null ? "Generation interrupted" : e.getMessage())); } catch (Exception ignored) {}
                emitter.complete();
            } finally {
                active.remove(generationId);
                activeThreads.remove(generationId);
                if (!answer.isEmpty() && (c.messages.isEmpty() || !"assistant".equals(c.messages.get(c.messages.size()-1).role))) {
                    c.messages.add(new Message("assistant", answer.toString(), request.modelId())); conversations.save(c);
                }
            }
        });
        return emitter;
    }
    public boolean stop(String id) {
        if (id == null) return false;
        InputStream input = active.remove(id);
        Thread worker = activeThreads.get(id);
        if (input != null) try { input.close(); } catch (Exception ignored) {}
        if (worker != null) worker.interrupt();
        return input != null || worker != null;
    }
    private void send(SseEmitter emitter, String event, Object data) throws Exception {
        emitter.send(SseEmitter.event().name(event).data(json.writeValueAsString(data), MediaType.TEXT_PLAIN));
    }
}
