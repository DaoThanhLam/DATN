
package com.vn.financemanage.service.chat;

import com.vn.financemanage.entity.Category;
import com.vn.financemanage.entity.Wallet;
import com.vn.financemanage.service.TransactionService;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ChatService {

    private static final Logger LOGGER =
            Logger.getLogger(ChatService.class.getName());

    private final GeminiService geminiService;
    private final AiContextService aiContextService;
    private final ChatbotToolRegistry toolRegistry;
    private final ChatbotToolDispatcher toolDispatcher;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionService transactionService;

    // Trạng thái chờ của các công cụ tra cứu.
    private final ConcurrentMap<String, ChatbotToolRegistry.ToolName>
            pendingRequests = new ConcurrentHashMap<>();

    // Bản nháp giao dịch đang được người dùng nhập.
    private final ConcurrentMap<String, TransactionDraft>
            pendingTransactions = new ConcurrentHashMap<>();

    private String pendingKey(Long userId, String sessionId) {
        return userId + ":" + sessionId;
    }

    public ChatService(
            GeminiService geminiService,
            AiContextService aiContextService,
            ChatbotToolRegistry toolRegistry,
            ChatbotToolDispatcher toolDispatcher,
            JdbcTemplate jdbcTemplate,
            TransactionService transactionService) {

        this.geminiService = geminiService;
        this.aiContextService = aiContextService;
        this.toolRegistry = toolRegistry;
        this.toolDispatcher = toolDispatcher;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionService = transactionService;
    }

    // =====================================================
    // THÔNG TIN BẢN NHÁP GIAO DỊCH
    // =====================================================

    private static class TransactionDraft {

        private String type;

        private BigDecimal amount;

        private Long categoryId;
        private String categoryName;

        private Long walletId;
        private String walletName;

        // Nếu không nhập ngày thì mặc định hôm nay.
        private LocalDate transactionDate = LocalDate.now();

        // Mô tả không bắt buộc, mặc định null.
        private String description;
    }

    // =====================================================
    // XỬ LÝ CHAT
    // =====================================================

    public String chat(
            String email,
            String sessionId,
            String message) {

        String reply;
        String status = "SUCCESS";

        try {

            Long userId = aiContextService.findUserIdByEmail(email);

            if (userId == null) {

                reply = "Không xác định được tài khoản. "
                        + "Bạn vui lòng đăng nhập lại.";

            } else if (message == null || message.isBlank()) {

                reply = "Bạn vui lòng nhập câu hỏi.";

            } else {

                String key = (sessionId == null || sessionId.isBlank())
                        ? null
                        : pendingKey(userId, sessionId);

                ChatbotToolRegistry.ToolName toolName =
                        toolRegistry.detectTool(message);

                // 1. Ưu tiên xử lý bản nháp giao dịch đang nhập.
                if (key != null && pendingTransactions.containsKey(key)) {

                    reply = handlePendingTransaction(
                            email,
                            key,
                            message
                    );

                }

                // 2. Bắt đầu tạo giao dịch mới.
                else if (toolName ==
                        ChatbotToolRegistry.ToolName.CREATE_TRANSACTION) {

                    if (key == null) {

                        reply = "Không xác định được phiên trò chuyện. "
                                + "Bạn vui lòng tải lại trang chatbot "
                                + "rồi thử lại.";

                    } else {

                        TransactionDraft draft = new TransactionDraft();

                        pendingTransactions.put(key, draft);

                        reply = handlePendingTransaction(
                                email,
                                key,
                                message
                        );
                    }
                }

                // 3. Xử lý yêu cầu đang chờ tên ví.
                else if (key != null
                        && pendingRequests.get(key)
                        == ChatbotToolRegistry.ToolName.WALLET_BALANCES
                        && toolName == null) {

                    reply = getWalletBalanceByName(userId, message);

                    if (reply != null) {
                        pendingRequests.remove(key);
                    } else {
                        reply = "Không tìm thấy ví có tên này. "
                                + "Bạn vui lòng nhập lại chính xác tên ví.";
                    }
                }

                else {

                    // Nếu người dùng chuyển sang yêu cầu tra cứu khác,
                    // hủy trạng thái chờ tên ví trước đó.
                    if (key != null && toolName != null) {
                        pendingRequests.remove(key);
                    }

                    if (toolName != null) {

                        String validationMessage =
                                validateToolRequest(toolName, message);

                        if (validationMessage != null) {

                            reply = validationMessage;

                            // Lưu trạng thái chờ tên ví.
                            if (key != null
                                    && toolName ==
                                    ChatbotToolRegistry.ToolName.WALLET_BALANCES
                                    && normalizeText(message).contains("vi nao")) {

                                pendingRequests.put(key, toolName);
                            }

                        } else {

                            reply = toolDispatcher.execute(
                                    toolName,
                                    userId
                            );
                        }

                    } else {

                        boolean financeQuestion =
                                needsFinancialContext(message);

                        String context = "";

                        if (financeQuestion) {
                            context = aiContextService.buildContext(userId);
                        }

                        String prompt = buildPrompt(
                                message,
                                context,
                                financeQuestion
                        );

                        reply = geminiService.ask(prompt);
                    }
                }
            }

        } catch (Exception e) {

            LOGGER.log(Level.SEVERE, "Chatbot xử lý thất bại", e);

            status = "FAILED";

            reply = "Xin lỗi, tôi chưa thể xử lý câu hỏi lúc này. "
                    + "Bạn vui lòng thử lại sau.";
        }

        saveChatLog(email, sessionId, message, reply, status);

        return reply;
    }

    // =====================================================
    // XỬ LÝ BẢN NHÁP GIAO DỊCH
    // =====================================================

    private String handlePendingTransaction(
            String email,
            String key,
            String message) {

        TransactionDraft draft = pendingTransactions.get(key);

        if (draft == null) {
            return "Không tìm thấy bản nháp giao dịch.";
        }

        synchronized (draft) {

            // Kiểm tra bản nháp còn tồn tại hay không.
            if (pendingTransactions.get(key) != draft) {
                return "Bản nháp giao dịch không còn tồn tại.";
            }

            String text = normalizeText(message);

            // 1. Hủy bản nháp nếu người dùng yêu cầu.
            if (text.equals("huy")
                    || text.equals("huy giao dich")
                    || text.equals("huy ban nhap")
                    || text.equals("khong luu")
                    || text.equals("bo qua")) {

                pendingTransactions.remove(key, draft);

                return "Đã hủy giao dịch. "
                        + "Giao dịch chưa được lưu vào hệ thống.";
            }

            // 2. Nhận diện loại giao dịch.
            if (draft.type == null) {

                if (containsAny(text,
                        "khoan thu",
                        "thu nhap",
                        "tien vao",
                        "nhan luong",
                        "thu tien")) {

                    draft.type = "INCOME";

                } else if (containsAny(text,
                        "khoan chi",
                        "chi tieu",
                        "tien ra",
                        "mua ",
                        "thanh toan",
                        "chi ")) {

                    draft.type = "EXPENSE";
                }
            }

            // 3. Nhận diện số tiền.
            // Cho phép cập nhật số tiền nếu người dùng nhập lại.
            BigDecimal extractedAmount = extractAmount(message);

            if (extractedAmount != null) {
                draft.amount = extractedAmount;
            }

            // 4. Nhận diện ngày giao dịch.
            LocalDate extractedDate = extractDate(message);

            if (extractedDate != null) {
                draft.transactionDate = extractedDate;
            }

            // 5. Nhận diện danh mục.
            if (draft.type != null) {

                List<Category> categories =
                        transactionService.getActiveCategories(draft.type);

                Category matchedCategory =
                        findMatchingCategory(categories, message);

                if (matchedCategory != null) {

                    draft.categoryId = matchedCategory.getId();
                    draft.categoryName = matchedCategory.getName();
                }
            }

            // 6. Nhận diện ví.
            List<Wallet> wallets =
                    transactionService.getWallets(email);

            Wallet matchedWallet =
                    findMatchingWallet(wallets, message);

            if (matchedWallet != null) {

                draft.walletId = matchedWallet.getId();
                draft.walletName = matchedWallet.getName();
            }

            // 7. Kiểm tra thông tin còn thiếu.

            if (draft.type == null) {

                return "Bạn muốn tạo giao dịch **thu nhập** "
                        + "hay **chi tiêu**?";
            }

            if (draft.amount == null) {

                return "Bạn muốn ghi nhận giao dịch với số tiền bao nhiêu? "
                        + "Ví dụ: 200000, 200k hoặc 1 triệu.";
            }

            if (draft.categoryId == null) {

                List<Category> categories =
                        transactionService.getActiveCategories(draft.type);

                if (categories.isEmpty()) {

                    pendingTransactions.remove(key, draft);

                    return "Hiện không có danh mục "
                            + "phù hợp cho loại giao dịch này. "
                            + "Bạn vui lòng kiểm tra lại danh mục trong hệ thống.";
                }

                StringBuilder result = new StringBuilder();

                result.append("Bạn vui lòng chọn danh mục ")
                        .append(draft.type.equals("INCOME")
                                ? "thu nhập"
                                : "chi tiêu")
                        .append(":\n");

                for (Category category : categories) {

                    result.append("- ")
                            .append(category.getName())
                            .append("\n");
                }

                return result.toString();
            }

            if (draft.walletId == null) {

                if (wallets.isEmpty()) {

                    pendingTransactions.remove(key, draft);

                    return "Bạn chưa có ví nào. "
                            + "Vui lòng tạo ví trước khi ghi nhận giao dịch.";
                }

                StringBuilder result = new StringBuilder();

                result.append("Bạn muốn sử dụng ví nào?\n");

                for (Wallet wallet : wallets) {

                    result.append("- ")
                            .append(wallet.getName())
                            .append("\n");
                }

                return result.toString();
            }

            // 8. Đã đủ thông tin: lưu giao dịch ngay lập tức.
            return saveTransaction(email, key, draft);
        }
    }

    // =====================================================
    // LƯU GIAO DỊCH NGAY KHI ĐỦ THÔNG TIN
    // =====================================================

    private String saveTransaction(
            String email,
            String key,
            TransactionDraft draft) {

        try {

            String result = transactionService.createTransaction(
                    email,
                    draft.walletId,
                    draft.categoryId,
                    draft.type,
                    "NORMAL",
                    null,
                    draft.amount,
                    draft.description,
                    draft.transactionDate
            );

            // TransactionService trả về null khi tạo thành công.
            if (result != null && !result.isBlank()) {
                return result;
            }

            // Xóa bản nháp sau khi lưu thành công.
            pendingTransactions.remove(key, draft);

            return """
                    Đã tạo giao dịch thành công!

                    - Loại giao dịch: %s
                    - Số tiền: %s VNĐ
                    - Danh mục: %s
                    - Ví: %s
                    - Ngày giao dịch: %s
                    """.formatted(
                    draft.type.equals("INCOME")
                            ? "Thu nhập"
                            : "Chi tiêu",
                    draft.amount.stripTrailingZeros().toPlainString(),
                    draft.categoryName,
                    draft.walletName,
                    draft.transactionDate.format(
                            DateTimeFormatter.ofPattern("dd/MM/yyyy")
                    )
            );

        } catch (IllegalArgumentException e) {

            LOGGER.log(
                    Level.WARNING,
                    "Không thể tạo giao dịch từ chatbot",
                    e
            );

            return "Không thể tạo giao dịch: "
                    + e.getMessage()
                    + "\n\nBạn có thể nhập lại thông tin "
                    + "hoặc gửi **Hủy giao dịch** để bỏ bản nháp.";

        } catch (Exception e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi khi lưu giao dịch từ chatbot",
                    e
            );

            return "Đã xảy ra lỗi khi lưu giao dịch. "
                    + "Bạn vui lòng thử lại hoặc gửi **Hủy giao dịch** "
                    + "để bỏ bản nháp.";
        }
    }

    // =====================================================
    // TÌM DANH MỤC
    // =====================================================

    private Category findMatchingCategory(
            List<Category> categories,
            String message) {

        String text = normalizeText(message);

        Category matched = null;

        for (Category category : categories) {

            String categoryName =
                    normalizeText(category.getName());

            if (text.equals(categoryName)
                    || text.contains(categoryName)) {

                if (matched != null) {
                    return null;
                }

                matched = category;
            }
        }

        return matched;
    }

    // =====================================================
    // TÌM VÍ
    // =====================================================

    private Wallet findMatchingWallet(
            List<Wallet> wallets,
            String message) {

        String text = normalizeText(message);

        Wallet matched = null;

        for (Wallet wallet : wallets) {

            String walletName =
                    normalizeText(wallet.getName());

            if (text.equals(walletName)
                    || text.contains(walletName)) {

                if (matched != null) {
                    return null;
                }

                matched = wallet;
            }
        }

        return matched;
    }

    // =====================================================
    // PHÂN TÍCH SỐ TIỀN
    // =====================================================

    private BigDecimal extractAmount(String message) {

        if (message == null || message.isBlank()) {
            return null;
        }

        String text = normalizeText(message);

        // Loại bỏ ngày dd/MM/yyyy hoặc dd-MM-yyyy.
        text = text.replaceAll(
                "\\b\\d{1,2}[/-]\\d{1,2}[/-]\\d{4}\\b",
                " "
        );

        // Ưu tiên số tiền có đơn vị.
        Pattern unitPattern = Pattern.compile(
                "(\\d+(?:[.,]\\d+)*)\\s*(trieu|nghin|ngan|dong|vnd|k|cu)\\b"
        );

        Matcher unitMatcher = unitPattern.matcher(text);

        try {

            if (unitMatcher.find()) {

                BigDecimal amount = parseAmountNumber(
                        unitMatcher.group(1)
                );

                String unit = unitMatcher.group(2);

                switch (unit) {

                    case "trieu" ->
                            amount = amount.multiply(
                                    BigDecimal.valueOf(1_000_000)
                            );

                    case "nghin", "ngan", "k" ->
                            amount = amount.multiply(
                                    BigDecimal.valueOf(1_000)
                            );

                    case "cu" ->
                            amount = amount.multiply(
                                    BigDecimal.valueOf(100_000)
                            );

                    default -> {
                        // dong, vnd: giữ nguyên giá trị.
                    }
                }

                return amount.compareTo(BigDecimal.ZERO) > 0
                        ? amount
                        : null;
            }

            // Trường hợp không ghi đơn vị.
            Pattern numberPattern = Pattern.compile(
                    "\\b\\d+(?:[.,]\\d{3})*\\b"
            );

            Matcher numberMatcher = numberPattern.matcher(text);

            if (numberMatcher.find()) {

                BigDecimal amount = parseAmountNumber(
                        numberMatcher.group()
                );

                return amount.compareTo(BigDecimal.ZERO) > 0
                        ? amount
                        : null;
            }

        } catch (NumberFormatException e) {

            LOGGER.log(
                    Level.WARNING,
                    "Không thể phân tích số tiền: " + message,
                    e
            );
        }

        return null;
    }

    private BigDecimal parseAmountNumber(String value) {

        String number = value.trim();

        // Nhiều dấu phân cách hoặc nhóm cuối có 3 chữ số
        // được hiểu là dấu phân cách hàng nghìn.
        if (number.matches("\\d{1,3}(?:[.,]\\d{3})+")) {

            number = number.replace(".", "")
                    .replace(",", "");

        } else {

            number = number.replace(",", ".");
        }

        return new BigDecimal(number);
    }

    // =====================================================
    // PHÂN TÍCH NGÀY GIAO DỊCH
    // =====================================================

    private LocalDate extractDate(String message) {

        if (message == null || message.isBlank()) {
            return null;
        }

        Pattern pattern = Pattern.compile(
                "\\b(\\d{1,2})[/-](\\d{1,2})[/-](\\d{4})\\b"
        );

        Matcher matcher = pattern.matcher(message);

        if (!matcher.find()) {
            return null;
        }

        try {

            String dateText = String.format(
                    "%02d/%02d/%s",
                    Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2)),
                    matcher.group(3)
            );

            return LocalDate.parse(
                    dateText,
                    DateTimeFormatter.ofPattern("dd/MM/uuuu")
            );

        } catch (DateTimeParseException | NumberFormatException e) {

            return null;
        }
    }

    // =====================================================
    // KIỂM TRA TỪ KHÓA
    // =====================================================

    private boolean containsAny(
            String text,
            String... keywords) {

        for (String keyword : keywords) {

            if (text.contains(keyword)) {
                return true;
            }
        }

        return false;
    }

    // =====================================================
    // TRA CỨU SỐ DƯ THEO TÊN VÍ
    // =====================================================

    private String getWalletBalanceByName(
            Long userId,
            String walletName) {

        List<Map<String, Object>> wallets =
                jdbcTemplate.queryForList(
                        """
                        SELECT name, balance
                        FROM wallets
                        WHERE user_id = ?
                        AND LOWER(name) = LOWER(?)
                        """,
                        userId,
                        walletName.trim()
                );

        if (wallets.isEmpty()) {
            return null;
        }

        if (wallets.size() > 1) {

            return "Có nhiều ví trùng tên. "
                    + "Bạn vui lòng kiểm tra lại tên ví.";
        }

        Map<String, Object> wallet = wallets.get(0);

        return "Số dư của ví "
                + wallet.get("name")
                + " là "
                + wallet.get("balance")
                + " VNĐ.";
    }

    // =====================================================
    // CHUẨN HÓA CHUỖI
    // =====================================================

    private String normalizeText(String message) {

        if (message == null) {
            return "";
        }

        String text = Normalizer.normalize(
                message.toLowerCase(Locale.ROOT).trim(),
                Normalizer.Form.NFD
        );

        return text.replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replaceAll("\\s+", " ");
    }

    // =====================================================
    // KIỂM TRA YÊU CẦU CÔNG CỤ
    // =====================================================

    private String validateToolRequest(
            ChatbotToolRegistry.ToolName toolName,
            String message) {

        if (toolName == null) {

            return "Tôi chưa xác định được công cụ phù hợp.";
        }

        if (message == null || message.isBlank()) {

            return "Bạn vui lòng nhập câu hỏi cần tra cứu.";
        }

        String text = normalizeText(message);

        boolean monthlyTool =
                toolName == ChatbotToolRegistry.ToolName.MONTHLY_SUMMARY
                || toolName == ChatbotToolRegistry.ToolName.CATEGORY_SPENDING
                || toolName == ChatbotToolRegistry.ToolName.BUDGET_STATUS;

        if (monthlyTool) {

            if (text.contains("thang truoc")
                    || text.contains("tuan truoc")
                    || text.contains("tuan nay")
                    || text.contains("hom qua")
                    || text.contains("nam ngoai")) {

                return "Công cụ hiện chỉ hỗ trợ dữ liệu tháng này. "
                        + "Tôi chưa thể trả lời chính xác cho "
                        + "khoảng thời gian bạn yêu cầu.";
            }

            if (text.matches(".*\\b(thang|nam)\\s+\\d+.*")) {

                return "Công cụ hiện chưa hỗ trợ tra cứu "
                        + "theo tháng hoặc năm cụ thể. "
                        + "Bạn có thể hỏi về tháng hiện tại.";
            }
        }

        if (toolName == ChatbotToolRegistry.ToolName.WALLET_BALANCES
                && text.contains("vi nao")) {

            return "Bạn muốn kiểm tra số dư của ví nào? "
                    + "Vui lòng cung cấp tên ví.";
        }

        if (toolName == ChatbotToolRegistry.ToolName.SAVING_GOALS
                && text.contains("muc tieu nao")) {

            return "Bạn muốn kiểm tra mục tiêu tiết kiệm nào? "
                    + "Vui lòng cung cấp tên mục tiêu.";
        }

        return null;
    }

    // =====================================================
    // XÂY DỰNG PROMPT GEMINI
    // =====================================================

    private String buildPrompt(
            String message,
            String context,
            boolean financeQuestion) {

        StringBuilder prompt = new StringBuilder();

        prompt.append("""
                Bạn là Finance AI, trợ lý tài chính cá nhân của website FinanceManage.
                Hãy trả lời bằng tiếng Việt, rõ ràng, thân thiện và dễ hiểu.
                Chia câu trả lời thành các ý khi cần thiết.
                Không khẳng định những thông tin mà bạn không có căn cứ.
                Không tự bịa ra số dư, giao dịch, thu nhập hoặc khoản nợ.
                """);

        if (financeQuestion) {

            prompt.append("\nDỮ LIỆU TÀI CHÍNH CỦA NGƯỜI DÙNG:\n");
            prompt.append(context);

            prompt.append("""

                    Quy tắc sử dụng dữ liệu:
                    - Ưu tiên số liệu trong phần dữ liệu ở trên.
                    - Chỉ kết luận những gì dữ liệu thực sự hỗ trợ.
                    - Nếu thiếu dữ liệu, hãy nói rõ rằng chưa đủ dữ liệu.
                    - Không tự tạo thêm giao dịch hoặc số tiền.
                    - Nếu câu hỏi cần số liệu không có trong ngữ cảnh,
                      hãy nói rằng hệ thống chưa cung cấp số liệu đó.
                    """);

        } else {

            prompt.append("""

                    Đây là câu hỏi kiến thức hoặc lời khuyên chung.
                    Trả lời trực tiếp, không giả định rằng bạn biết số liệu
                    tài chính cá nhân của người dùng.
                    """);
        }

        prompt.append("\nCÂU HỎI NGƯỜI DÙNG:\n");
        prompt.append(message);
        prompt.append("\n\nHãy trả lời câu hỏi trên.");

        return prompt.toString();
    }

    // =====================================================
    // NHẬN DIỆN CÂU HỎI CẦN DỮ LIỆU TÀI CHÍNH
    // =====================================================

    private boolean needsFinancialContext(String message) {

        String text = message.toLowerCase(Locale.ROOT);

        List<String> keywords = Arrays.asList(
                "số dư", "ví của tôi", "ví tiền",
                "thu nhập", "chi tiêu", "đã tiêu",
                "khoản chi", "giao dịch", "ngân sách",
                "tiết kiệm", "mục tiêu", "khoản nợ",
                "công nợ", "đang nợ", "còn nợ",
                "trả nợ", "cho vay", "vay tiền",
                "tài chính của tôi", "tình hình tài chính",
                "tháng này", "tuần này",
                "danh mục chi", "bao nhiêu tiền",
                "tổng số tiền", "còn lại bao nhiêu"
        );

        for (String keyword : keywords) {

            if (text.contains(keyword)) {
                return true;
            }
        }

        return false;
    }

    // =====================================================
    // LƯU LỊCH SỬ CHAT
    // =====================================================

    private void saveChatLog(
            String email,
            String sessionId,
            String message,
            String reply,
            String status) {

        try {

            jdbcTemplate.update(
                    """
                    INSERT INTO chat_logs
                        (user_id, session_id, user_message,
                         bot_reply, status, created_at)
                    SELECT id, ?, ?, ?, ?, CURRENT_TIMESTAMP
                    FROM users
                    WHERE email = ?
                    LIMIT 1
                    """,
                    sessionId,
                    message,
                    reply,
                    status,
                    email
            );

        } catch (Exception e) {

            LOGGER.log(
                    Level.WARNING,
                    "Không lưu được chat_logs",
                    e
            );
        }
    }

    // =====================================================
    // LẤY DANH SÁCH PHIÊN TRÒ CHUYỆN
    // =====================================================

    public List<Map<String, Object>> getRecentConversations(String email) {

        Long userId = aiContextService.findUserIdByEmail(email);

        if (userId == null) {
            return List.of();
        }

        return jdbcTemplate.query(
                """
                SELECT
                    session_id,
                    MAX(created_at) AS last_message_at,
                    COUNT(*) AS message_count
                FROM chat_logs
                WHERE user_id = ?
                  AND session_id IS NOT NULL
                GROUP BY session_id
                ORDER BY last_message_at DESC
                """,
                (rs, rowNum) -> {

                    Map<String, Object> item = new HashMap<>();

                    item.put("sessionId", rs.getString("session_id"));
                    item.put("lastMessageAt", rs.getTimestamp("last_message_at"));
                    item.put("messageCount", rs.getLong("message_count"));

                    return item;
                },
                userId
        );
    }

    // =====================================================
    // LẤY TIN NHẮN CỦA MỘT PHIÊN
    // =====================================================

    public List<Map<String, Object>> getConversationMessages(
            String email,
            String sessionId) {

        Long userId = aiContextService.findUserIdByEmail(email);

        if (userId == null) {
            return List.of();
        }

        return jdbcTemplate.query(
                """
                SELECT
                    id,
                    user_message,
                    bot_reply,
                    status,
                    created_at
                FROM chat_logs
                WHERE user_id = ?
                  AND session_id = ?
                ORDER BY created_at ASC, id ASC
                """,
                (rs, rowNum) -> {

                    Map<String, Object> item = new HashMap<>();

                    item.put("id", rs.getLong("id"));
                    item.put("userMessage", rs.getString("user_message"));
                    item.put("botReply", rs.getString("bot_reply"));
                    item.put("status", rs.getString("status"));
                    item.put("createdAt", rs.getTimestamp("created_at"));

                    return item;
                },
                userId,
                sessionId
        );
    }

    // =====================================================
    // XÓA LỊCH SỬ TRÒ CHUYỆN
    // =====================================================

    public boolean deleteConversation(
            String email,
            String sessionId) {

        Long userId = aiContextService.findUserIdByEmail(email);

        if (userId == null
                || sessionId == null
                || sessionId.isBlank()) {

            return false;
        }

        int deletedRows = jdbcTemplate.update(
                """
                DELETE FROM chat_logs
                WHERE user_id = ?
                AND session_id = ?
                """,
                userId,
                sessionId
        );

        String key = pendingKey(userId, sessionId);

        // Xóa trạng thái đang chờ của phiên.
        pendingRequests.remove(key);
        pendingTransactions.remove(key);

        return deletedRows > 0;
    }
}
