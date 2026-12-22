
package com.vn.financemanage.service.chat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;
import reactor.util.retry.Retry;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import reactor.core.Exceptions;

@Service
public class GeminiService {

    private static final Logger log =
            LoggerFactory.getLogger(GeminiService.class);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${gemini.api.key:}")
    private String apiKey;

    @Value("${gemini.model:gemini-3.8-flash}")
    private String model;

    @Value("${gemini.fallback-models:}")
    private String fallbackModels;

    @Value("${chatbot.timeout-seconds:90}")
    private long timeoutSeconds;

    public GeminiService(
            WebClient.Builder webClientBuilder,
            ObjectMapper objectMapper) {

        this.webClient = webClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    private String askModel(String prompt, String modelName) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "Chưa cấu hình gemini.api.key");
        }

        log.info("Đang gọi Gemini API với model: {}", modelName);
        String json;

        try {
                        
                json = webClient.post()
                        .uri(uriBuilder -> uriBuilder
                                .scheme("https")
                                .host("generativelanguage.googleapis.com")
                                .path("/v1beta/models/{model}:generateContent")
                                .build(modelName))
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(Map.of(
                                "contents", List.of(
                                        Map.of(
                                                "parts", List.of(
                                                        Map.of("text", prompt)
                                                )
                                        )
                                ),
                                "generationConfig", Map.of(
                                        "maxOutputTokens", 1024
                                )
                        ))
                        .retrieve()
                        .bodyToMono(String.class)
                        // Giới hạn mỗi lần gọi Gemini tối đa 20 giây
                        .timeout(Duration.ofSeconds(20))
                        // Thử lại tối đa 2 lần nếu gặp lỗi tạm thời
                        .retryWhen(
                                Retry.backoff(2, Duration.ofSeconds(2))
                                        .maxBackoff(Duration.ofSeconds(8))
                                        .jitter(0.5)
                                        .filter(error -> {
                                        Throwable cause = Exceptions.unwrap(error);

                                        // Thử lại nếu hết thời gian chờ
                                        if (cause instanceof TimeoutException) {
                                                return true;
                                        }

                                        // Thử lại nếu Gemini trả lỗi HTTP tạm thời
                                        if (cause instanceof WebClientResponseException ex) {
                                                int status = ex.getStatusCode().value();

                                                return status == 429
                                                        || status == 500
                                                        || status == 502
                                                        || status == 503
                                                        || status == 504;
                                        }

                                        // Thử lại nếu lỗi kết nối mạng
                                        return cause instanceof WebClientRequestException;
                                        })
                                        .onRetryExhaustedThrow(
                                                (spec, signal) -> signal.failure()
                                        )
                        )
                        // Giới hạn tổng thời gian chờ của chuỗi gọi API
                        .block(Duration.ofSeconds(timeoutSeconds));


        } catch (WebClientResponseException e) {
            log.error(
                    "Gemini trả về HTTP {}: {}",
                    e.getStatusCode(),
                    e.getResponseBodyAsString()
            );

            throw new IllegalStateException(
                    "Gemini API trả về HTTP "
                            + e.getStatusCode(), e);

        } catch (WebClientRequestException e) {
            log.error("Không thể kết nối đến Gemini API", e);

            throw new IllegalStateException(
                    "Không kết nối được Gemini API. "
                            + "Hãy kiểm tra mạng hoặc kết nối HTTPS.", e);

        } catch (RuntimeException e) {
            Throwable cause = Exceptions.unwrap(e);

            if (cause instanceof TimeoutException
                    || e.getMessage() != null
                    && e.getMessage().toLowerCase().contains("timeout")) {

                log.error(
                        "Gemini API timeout sau {} giây",
                        timeoutSeconds
                );

                throw new IllegalStateException(
                        "Gemini phản hồi quá thời gian chờ.", e);
            }

            throw e;
        }

        if (json == null || json.isBlank()) {
            throw new IllegalStateException(
                    "Gemini trả về phản hồi rỗng.");
        }

        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode candidates = root.path("candidates");

            if (!candidates.isArray() || candidates.isEmpty()) {
                log.error("Gemini không có candidates: {}", json);

                throw new IllegalStateException(
                        "Gemini không trả về câu trả lời. "
                                + "Có thể yêu cầu bị chặn hoặc mô hình không tạo được nội dung.");
            }

            JsonNode parts = candidates.get(0)
                    .path("content")
                    .path("parts");

            StringBuilder answer = new StringBuilder();

            if (parts.isArray()) {
                for (JsonNode part : parts) {
                    JsonNode textNode = part.get("text");

                    if (textNode != null && textNode.isTextual()) {
                        if (!answer.isEmpty()) {
                            answer.append("\n");
                        }

                        answer.append(textNode.asText());
                    }
                }
            }

            if (answer.toString().isBlank()) {
                log.error("Gemini không có nội dung text: {}", json);

                throw new IllegalStateException(
                        "Gemini không trả về nội dung văn bản.");
            }

            return answer.toString().trim();

        } catch (Exception e) {
            if (e instanceof IllegalStateException) {
                throw (IllegalStateException) e;
            }

            throw new IllegalStateException(
                    "Không đọc được phản hồi JSON từ Gemini.", e);
        }
    }
    public String ask(String prompt) {

        if (apiKey == null || apiKey.isBlank()) {
                throw new IllegalStateException(
                        "Chưa cấu hình gemini.api.key");
        }

        java.util.List<String> models =
                new java.util.ArrayList<>();

        if (model != null && !model.isBlank()) {
                models.add(model.trim());
        }

        if (fallbackModels != null && !fallbackModels.isBlank()) {
                for (String item : fallbackModels.split(",")) {
                String name = item.trim();

                if (!name.isBlank() && !models.contains(name)) {
                        models.add(name);
                }
                }
        }

        if (models.isEmpty()) {
                throw new IllegalStateException(
                        "Chưa cấu hình model Gemini");
        }

        RuntimeException lastError = null;

        for (String configuredModel : models) {

                String modelName = configuredModel.startsWith("models/")
                        ? configuredModel.substring("models/".length())
                        : configuredModel;

                try {
                return askModel(prompt, modelName);

                } catch (RuntimeException e) {
                lastError = e;

                if (!canFallback(e)) {
                        throw e;
                }

                log.warn(
                        "Model {} gặp lỗi tạm thời, "
                                + "thử model tiếp theo",
                        modelName
                );
                }
        }

        throw new IllegalStateException(
                "Các model Gemini đều không phản hồi được.",
                lastError
        );
}
private boolean canFallback(Throwable error) {

    Throwable cause = error;

    while (cause != null) {

        if (cause instanceof TimeoutException
                || cause instanceof WebClientRequestException) {
            return true;
        }

        if (cause instanceof WebClientResponseException ex) {
            int status = ex.getStatusCode().value();

            return status == 429
                    || status == 500
                    || status == 502
                    || status == 503
                    || status == 504;
        }

        cause = cause.getCause();
    }

    return false;
}

}
