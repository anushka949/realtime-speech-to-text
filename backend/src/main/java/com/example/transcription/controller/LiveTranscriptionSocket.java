package com.example.transcription.controller;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableWebSocket
public class LiveTranscriptionSocket implements WebSocketConfigurer {
    private static final String GEMINI_URL = "wss://generativelanguage.googleapis.com/ws/"
            + "google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent";
    private static final String CONNECTION = "geminiConnection";
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private final JsonMapper json = JsonMapper.builder().build();

    @Value("${GEMINI_API_KEY:}")
    private String apiKey;

    @Value("${GEMINI_LIVE_MODEL:gemini-3.1-flash-live-preview}")
    private String model;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(new AbstractWebSocketHandler() {
            @Override
            public void afterConnectionEstablished(WebSocketSession browser) {
                browser.setBinaryMessageSizeLimit(8192);
                browser.setTextMessageSizeLimit(128);
                if (apiKey.isBlank()) {
                    fail(browser, "Set GEMINI_API_KEY in the Spring Boot terminal and restart the backend.");
                    return;
                }

                var listener = new GeminiListener(browser);
                browser.getAttributes().put(CONNECTION, listener);
                var uri = URI.create(GEMINI_URL + "?key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8));
                client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10))
                        .buildAsync(uri, listener)
                        .whenComplete((socket, error) -> {
                            if (error != null) fail(browser, "Could not connect to Gemini Live. Check API key, model access, and quota.");
                            else if (!browser.isOpen()) socket.abort();
                        });
                CompletableFuture.delayedExecutor(15, TimeUnit.SECONDS).execute(() -> {
                    if (!listener.ready) fail(browser, "Gemini Live did not finish setting up.");
                });
            }

            @Override
            protected void handleBinaryMessage(WebSocketSession browser, BinaryMessage message) {
                var listener = (GeminiListener) browser.getAttributes().get(CONNECTION);
                if (listener == null || !listener.ready || listener.finishing) return;
                byte[] pcm = new byte[message.getPayloadLength()];
                message.getPayload().get(pcm);
                listener.send(Map.of("realtimeInput", Map.of("audio", Map.of(
                        "mimeType", "audio/pcm;rate=16000",
                        "data", Base64.getEncoder().encodeToString(pcm)))));
            }

            @Override
            protected void handleTextMessage(WebSocketSession browser, TextMessage message) {
                var listener = (GeminiListener) browser.getAttributes().get(CONNECTION);
                if (listener == null || !listener.ready || listener.finishing || !message.getPayload().equals("stop")) return;
                listener.finishing = true;
                listener.send(Map.of("realtimeInput", Map.of("audioStreamEnd", true)));
            }

            @Override
            public void afterConnectionClosed(WebSocketSession browser, CloseStatus status) {
                var listener = (GeminiListener) browser.getAttributes().remove(CONNECTION);
                if (listener != null && listener.socket != null) listener.socket.abort();
            }
        }, "/api/live-transcription");
    }

    private void deliver(WebSocketSession browser, Map<String, ?> message) throws IOException {
        synchronized (browser) {
            if (browser.isOpen()) browser.sendMessage(new TextMessage(json.writeValueAsString(message)));
        }
    }

    private void fail(WebSocketSession browser, String message) {
        try {
            deliver(browser, Map.of("type", "error", "message", message));
            if (browser.isOpen()) browser.close(CloseStatus.SERVER_ERROR);
        } catch (IOException ignored) {
            // The browser may already have disconnected.
        }
    }

    private final class GeminiListener implements WebSocket.Listener {
        private final WebSocketSession browser;
        private final java.io.ByteArrayOutputStream binary = new java.io.ByteArrayOutputStream();
        private final StringBuilder text = new StringBuilder();
        private volatile WebSocket socket;
        private volatile boolean ready;
        private volatile boolean finishing;

        private GeminiListener(WebSocketSession browser) {
            this.browser = browser;
        }

        @Override
        public void onOpen(WebSocket upstream) {
            socket = upstream;
            if (!browser.isOpen()) {
                upstream.abort();
                return;
            }
            String modality = model.equals("gemini-3.5-transcribe-live") ? "TEXT" : "AUDIO";
            send(Map.of("setup", Map.of(
                    "model", "models/" + model,
                    "generationConfig", Map.of("responseModalities", new String[]{modality}),
                    "inputAudioTranscription", Map.of())));
            upstream.request(1);
        }

        private void send(Map<String, ?> message) {
            try {
                socket.sendText(json.writeValueAsString(message), true)
                        .orTimeout(5, TimeUnit.SECONDS).join();
            } catch (RuntimeException error) {
                fail(browser, "Gemini Live stopped accepting audio.");
            }
        }

        @Override
        public CompletionStage<?> onText(WebSocket upstream, CharSequence chunk, boolean last) {
            text.append(chunk);
            if (last) {
                receive(text.toString());
                text.setLength(0);
            }
            upstream.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket upstream, ByteBuffer chunk, boolean last) {
            byte[] bytes = new byte[chunk.remaining()];
            chunk.get(bytes);
            binary.writeBytes(bytes);
            if (last) {
                receive(binary.toString(StandardCharsets.UTF_8));
                binary.reset();
            }
            upstream.request(1);
            return null;
        }

        private void receive(String message) {
            try {
                var event = json.readTree(message);
                if (event.has("setupComplete")) {
                    ready = true;
                    deliver(browser, Map.of("type", "ready"));
                }
                var content = event.path("serverContent");
                String transcript = content.path("inputTranscription").path("text").asText("");
                if (!transcript.isEmpty()) {
                    deliver(browser, Map.of("type", "transcript", "text", transcript));
                }
                if (finishing && content.path("turnComplete").asBoolean(false)) {
                    deliver(browser, Map.of("type", "done"));
                }
                if (event.has("error") || event.has("goAway")) {
                    fail(browser, "Gemini Live ended the session. Check model access or quota and try again.");
                }
            } catch (IOException | RuntimeException error) {
                fail(browser, "Could not read the response from Gemini Live.");
            }
        }

        @Override
        public CompletionStage<?> onClose(WebSocket upstream, int statusCode, String reason) {
            fail(browser, "Gemini Live closed the connection (code " + statusCode + ").");
            return null;
        }

        @Override
        public void onError(WebSocket upstream, Throwable error) {
            fail(browser, "The Gemini Live connection was interrupted.");
        }
    }
}
