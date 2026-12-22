package com.vn.financemanage.dto;

import com.vn.financemanage.entity.AdminAnnouncement;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class AdminAnnouncementRequest {

    @NotBlank(message = "Vui lòng nhập tiêu đề")
    @Size(max = 255, message = "Tiêu đề không được vượt quá 255 ký tự")
    private String title;

    @NotBlank(message = "Vui lòng nhập nội dung thông báo")
    private String message;

    @NotNull(message = "Vui lòng chọn loại thông báo")
    private AdminAnnouncement.Type type = AdminAnnouncement.Type.GENERAL;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public AdminAnnouncement.Type getType() {
        return type;
    }

    public void setType(AdminAnnouncement.Type type) {
        this.type = type;
    }
}