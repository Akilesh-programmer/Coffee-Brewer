package com.charbot.lms.service;

import com.charbot.lms.entity.AppSettings;
import com.charbot.lms.entity.Conversation;
import com.charbot.lms.entity.Conversation.Message;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ContextService {
    private final LMStudioService lm;
    private final SettingsService settings;
    private final ConversationService conversations;
    public ContextService(LMStudioService lm, SettingsService settings, ConversationService conversations) {
        this.lm = lm; this.settings = settings; this.conversations = conversations;
    }
    public record ContextPlan(List<Map<String,String>> messages, int promptTokens, int windowTokens,
                              int maxOutputTokens, boolean compacted, String source) {}
    public record ContextPreview(int estimatedPromptTokens, int promptBudgetTokens, int windowTokens,
                                 boolean needsCompaction, boolean memoryActive, String source) {}

    public ContextPreview preview(Conversation conversation, String modelId) {
        AppSettings preferences = settings.get();
        LMStudioService.ContextInfo model = lm.contextInfo(modelId, preferences.contextWindowTokens);
        int output = Math.min(preferences.maxTokens, Math.max(256, model.windowTokens() / 4));
        int budget = model.windowTokens() - output - 128;
        int used = estimate(history(conversation, preferences.systemPrompt, firstUncompacted(conversation)));
        return new ContextPreview(used, budget, model.windowTokens(), used > budget,
            conversation.memorySummary != null && !conversation.memorySummary.isBlank(), model.source());
    }

    public ContextPlan prepare(Conversation conversation, String modelId) throws Exception {
        boolean assignedIds = false;
        for (Message message : conversation.messages) {
            if (message.id == null || message.id.isBlank()) { message.id = UUID.randomUUID().toString(); assignedIds = true; }
        }
        if (assignedIds) conversations.save(conversation);
        AppSettings preferences = settings.get();
        LMStudioService.ContextInfo model = lm.contextInfo(modelId, preferences.contextWindowTokens);
        int window = model.windowTokens();
        int output = Math.min(preferences.maxTokens, Math.max(256, window / 4));
        int promptBudget = window - output - 128;
        if (promptBudget < 256) throw new IllegalArgumentException("Loaded model context is too small for chat. Increase its context length in LM Studio.");
        boolean compacted = false;
        for (int attempt = 0; attempt <= conversation.messages.size(); attempt++) {
            int first = firstUncompacted(conversation);
            List<Map<String,String>> history = history(conversation, preferences.systemPrompt, first);
            int used = estimate(history);
            if (used <= promptBudget) return new ContextPlan(history, used, window, output, compacted, model.source());
            if (conversation.messages.size() - first < 2)
                throw new IllegalArgumentException("The latest message exceeds this model's context window. Shorten it or load the model with a larger context length.");
            int take = 0;
            int removed = 0;
            int summaryAllowance = Math.min(256, Math.max(96, promptBudget / 4));
            while (first + take < conversation.messages.size() - 1 && used - removed + summaryAllowance > promptBudget) {
                removed += estimate(messageMap(conversation.messages.get(first + take)));
                take++;
            }
            if (take == 0) take = 1;
            List<Message> old = new ArrayList<>(conversation.messages.subList(first, first + take));
            String summary = summarize(modelId, conversation.memorySummary, old, window);
            conversation.memorySummary = summary;
            conversation.compactedThroughMessageId = old.get(old.size() - 1).id;
            conversations.save(conversation);
            compacted = true;
        }
        throw new IllegalStateException("Could not fit conversation into the loaded model context.");
    }

    private int firstUncompacted(Conversation c) {
        if (c.compactedThroughMessageId == null) return 0;
        for (int i = 0; i < c.messages.size(); i++)
            if (c.compactedThroughMessageId.equals(c.messages.get(i).id)) return i + 1;
        c.compactedThroughMessageId = null;
        c.memorySummary = null;
        return 0;
    }
    private List<Map<String,String>> history(Conversation c, String systemPrompt, int first) {
        List<Map<String,String>> result = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) result.add(Map.of("role", "system", "content", systemPrompt));
        if (c.memorySummary != null && !c.memorySummary.isBlank()) result.add(Map.of("role", "system", "content", "Relevant memory from earlier turns:\n" + c.memorySummary));
        for (int i = first; i < c.messages.size(); i++) {
            Map<String,String> message = messageMap(c.messages.get(i));
            if (!message.get("content").isBlank()) result.add(message);
        }
        return result;
    }
    private Map<String,String> messageMap(Message m) {
        String content = m.content == null ? "" : m.content;
        if ("assistant".equals(m.role)) content = content.replaceFirst("(?s)^\\s*<think>.*?</(?:think|exit)>\\s*", "");
        return Map.of("role", m.role, "content", content);
    }
    private int estimate(List<Map<String,String>> messages) {
        return messages.stream().mapToInt(this::estimate).sum();
    }
    private int estimate(Map<String,String> message) {
        String content = message.get("content");
        return 12 + (content.codePointCount(0, content.length()) + 2) / 3;
    }
    private String summarize(String modelId, String previous, List<Message> old, int window) throws Exception {
        int output = Math.min(256, Math.max(96, window / 8));
        int chunkChars = Math.max(600, (window - output - 400) * 5 / 2);
        StringBuilder transcript = new StringBuilder();
        for (Message message : old) transcript.append(message.role).append(": ").append(messageMap(message).get("content")).append("\n\n");
        String summary = previous == null ? "" : previous;
        String text = transcript.toString();
        for (int offset = 0; offset < text.length(); offset += chunkChars) {
            String chunk = text.substring(offset, Math.min(text.length(), offset + chunkChars));
            String instruction = "Update a concise factual memory for an ongoing chat. Preserve user preferences, named facts, decisions, and unresolved questions. Do not invent details. Return only the updated memory, with no reasoning tags.";
            String prompt = "Memory so far:\n" + summary + "\n\nNew earlier conversation:\n" + chunk;
            summary = lm.complete(modelId, List.of(Map.of("role", "system", "content", instruction),
                Map.of("role", "user", "content", prompt)), output).strip();
        }
        return summary;
    }
}
