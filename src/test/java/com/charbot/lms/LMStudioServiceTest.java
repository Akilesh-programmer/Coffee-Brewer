package com.charbot.lms;

import com.charbot.lms.entity.AppSettings;
import com.charbot.lms.service.LMStudioService;
import com.charbot.lms.service.SettingsService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LMStudioServiceTest {
    HttpServer server;
    LMStudioService lm;
    AtomicReference<String> completion = new AtomicReference<>();

    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/models", exchange -> {
            byte[] body = "{\"data\":[{\"id\":\"real-model-a\"},{\"id\":\"real-model-b\"}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length); exchange.getResponseBody().write(body); exchange.close();
        });
        server.createContext("/v1/chat/completions", exchange -> {
            completion.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = "data: {\"choices\":[{\"delta\":{\"content\":\"Hello\"}}]}\n\ndata: {\"choices\":[{\"delta\":{\"content\":\" world\"}}]}\n\ndata: [DONE]\n\n".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, body.length); exchange.getResponseBody().write(body); exchange.close();
        });
        server.createContext("/api/v1/models", exchange -> {
            byte[] body = "{\"models\":[{\"key\":\"real-model-b\",\"type\":\"llm\",\"max_context_length\":8192,\"loaded_instances\":[{\"config\":{\"context_length\":2048}}]}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length); exchange.getResponseBody().write(body); exchange.close();
        });
        server.start();
        AppSettings settings = new AppSettings(); settings.lmStudioUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
        SettingsService service = mock(SettingsService.class); when(service.get()).thenReturn(settings);
        lm = new LMStudioService(service, new ObjectMapper());
    }

    @AfterEach void stop() { server.stop(0); }

    @Test void discoversIdsAndStreamsSelectedModelWithContext() throws Exception {
        assertEquals(List.of("real-model-a", "real-model-b"), lm.models());
        lm.validate("real-model-b");
        assertEquals(2048, lm.contextInfo("real-model-b", 32768).windowTokens());
        assertThrows(IllegalArgumentException.class, () -> lm.validate("missing"));
        List<String> tokens = new ArrayList<>();
        lm.stream("real-model-b", List.of(Map.of("role", "user", "content", "Previous message")), tokens::add, input -> {});
        assertEquals("Hello world", String.join("", tokens));
        assertTrue(completion.get().contains("real-model-b"));
        assertTrue(completion.get().contains("Previous message"));
    }
}
