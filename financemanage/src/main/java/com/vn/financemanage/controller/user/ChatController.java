
package com.vn.financemanage.controller.user;

import com.vn.financemanage.dto.chat.ChatRequest;
import com.vn.financemanage.dto.chat.ChatResponse;
import com.vn.financemanage.entity.User;
import com.vn.financemanage.service.UserService;
import com.vn.financemanage.service.chat.ChatService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;

import jakarta.servlet.http.HttpSession;
import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequestMapping("/chatbot")
public class ChatController {

    private final ChatService chatService;
    private final UserService userService;

    public ChatController(
            ChatService chatService,
            UserService userService
    ) {
        this.chatService = chatService;
        this.userService = userService;
    }

    // Mở giao diện chatbot tại /chatbot
    @GetMapping
    public String chatbotPage(
            Principal principal,
            Model model
    ) {
        if (principal != null) {
            User user = userService.findByEmail(
                    principal.getName()
            );

            model.addAttribute("user", user);
        }

        model.addAttribute("currentPage", "chatbot");

        return "user/chatbot";
    }

    // API nhận câu hỏi từ chatbot.html
    @PostMapping("/api/message")
    @ResponseBody
    public ResponseEntity<ChatResponse> sendMessage(
            @RequestBody ChatRequest request,
            Principal principal,
            HttpSession session
    ) {

        if (principal == null) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(new ChatResponse(
                            "Bạn cần đăng nhập để sử dụng trợ lý AI."
                    ));
        }

        if (request == null
                || request.getMessage() == null
                || request.getMessage().trim().isEmpty()) {

            return ResponseEntity
                    .badRequest()
                    .body(new ChatResponse(
                            "Vui lòng nhập câu hỏi trước khi gửi."
                    ));
        }

        String message = request.getMessage().trim();

        if (message.length() > 4000) {
            return ResponseEntity
                    .badRequest()
                    .body(new ChatResponse(
                            "Câu hỏi không được vượt quá 4000 ký tự."
                    ));
        }

        String sessionId = session.getId();

        try {
            String reply = chatService.chat(
                    principal.getName(),
                    sessionId,
                    message
            );

            return ResponseEntity.ok(
                    new ChatResponse(reply)
            );

        } catch (Exception e) {
            System.err.println(
                    "Chatbot error: " + e.getMessage()
            );

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new ChatResponse(
                            "Xin lỗi, hệ thống đang gặp sự cố. "
                            + "Bạn vui lòng thử lại sau."
                    ));
        }
    }

    
/**
 * API lấy tối đa 2 cuộc trò chuyện gần đây.
 */
@GetMapping("/api/history")
@ResponseBody
public ResponseEntity<?> getChatHistory(Principal principal) {
    if (principal == null) {
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body("Bạn cần đăng nhập.");
    }

    List<Map<String, Object>> history =
            chatService.getRecentConversations(principal.getName());

    return ResponseEntity.ok(history);
}

/**
 * API đọc lại tin nhắn của một cuộc trò chuyện.
 */
@GetMapping("/api/history/{sessionId}")
@ResponseBody
public ResponseEntity<?> getConversationHistory(
        @PathVariable String sessionId,
        Principal principal
) {
    if (principal == null) {
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body("Bạn cần đăng nhập.");
    }

    List<Map<String, Object>> messages =
            chatService.getConversationMessages(
                    principal.getName(),
                    sessionId
            );

    return ResponseEntity.ok(messages);
}
/**
 * API xóa toàn bộ lịch sử của một cuộc trò chuyện.
 */
@DeleteMapping("/api/history/{sessionId}")
@ResponseBody
public ResponseEntity<?> deleteConversation(
        @PathVariable String sessionId,
        Principal principal
) {
    if (principal == null) {
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", "Bạn cần đăng nhập."));
    }

    boolean deleted = chatService.deleteConversation(
            principal.getName(),
            sessionId
    );

    if (!deleted) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(Map.of(
                        "message",
                        "Không tìm thấy cuộc trò chuyện hoặc lịch sử đã được xóa."
                ));
    }

    return ResponseEntity.ok(
            Map.of("message", "Đã xóa cuộc trò chuyện thành công.")
    );
}
}
