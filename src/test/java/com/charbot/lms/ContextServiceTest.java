package com.charbot.lms;

import com.charbot.lms.entity.AppSettings;
import com.charbot.lms.entity.Conversation;
import com.charbot.lms.entity.Conversation.Message;
import com.charbot.lms.service.ContextService;
import com.charbot.lms.service.ConversationService;
import com.charbot.lms.service.LMStudioService;
import com.charbot.lms.service.SettingsService;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ContextServiceTest {
    @Test void compactsOldTurnsButKeepsFullConversation() throws Exception {
        LMStudioService lm = mock(LMStudioService.class);
        SettingsService settings = mock(SettingsService.class);
        ConversationService conversations = mock(ConversationService.class);
        AppSettings preferences = new AppSettings(); preferences.contextWindowTokens = 32768;
        when(settings.get()).thenReturn(preferences);
        when(lm.contextInfo("model", 32768)).thenReturn(new LMStudioService.ContextInfo(2048, true, "loaded model"));
        when(lm.complete(eq("model"), anyList(), anyInt())).thenReturn("User prefers short explanations; earlier topic was geometry.");
        Conversation conversation = new Conversation();
        for (int i = 0; i < 8; i++) conversation.messages.add(new Message(i % 2 == 0 ? "user" : "assistant", "Geometry detail ".repeat(45), "model"));
        conversation.messages.add(new Message("user", "What was the project about?", "model"));
        conversation.messages.get(0).id = null;
        List<Message> original = List.copyOf(conversation.messages);
        ContextService.ContextPlan plan = new ContextService(lm, settings, conversations).prepare(conversation, "model");
        assertTrue(plan.compacted());
        assertEquals(9, conversation.messages.size());
        assertEquals(original, conversation.messages);
        assertNotNull(conversation.compactedThroughMessageId);
        assertNotNull(conversation.messages.get(0).id);
        assertTrue(original.indexOf(original.stream().filter(m -> m.id.equals(conversation.compactedThroughMessageId)).findFirst().orElseThrow()) >= 2);
        assertTrue(plan.messages().stream().anyMatch(m -> m.get("content").contains("User prefers short explanations")));
        assertTrue(plan.messages().stream().anyMatch(m -> m.get("content").contains("Geometry detail")));
        assertTrue(plan.promptTokens() <= plan.windowTokens() - plan.maxOutputTokens() - 128);
        verify(lm, atLeastOnce()).complete(eq("model"), anyList(), anyInt());
        verify(conversations, atLeastOnce()).save(conversation);
    }
}
