
package com.vn.financemanage.controller.admin;

import com.vn.financemanage.dto.AdminAnnouncementRequest;
import com.vn.financemanage.entity.AdminAnnouncement;
import com.vn.financemanage.service.AdminAnnouncementService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/admin/announcements")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAnnouncementController {

    private final AdminAnnouncementService announcementService;

    public AdminAnnouncementController(
            AdminAnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @ModelAttribute("announcementTypes")
    public AdminAnnouncement.Type[] announcementTypes() {
        return AdminAnnouncement.Type.values();
    }

    private void prepareList(Model model, String keyword) {
        model.addAttribute(
                "announcements",
                announcementService.searchAnnouncements(keyword)
        );
        model.addAttribute("keyword", keyword);
        model.addAttribute("currentPage", "announcements");
    }

    // Danh sách và tìm kiếm
    @GetMapping
    public String listAnnouncements(
            @RequestParam(required = false) String keyword,
            Model model) {

        prepareList(model, keyword);

        if (!model.containsAttribute("announcementRequest")) {
            model.addAttribute(
                    "announcementRequest",
                    new AdminAnnouncementRequest()
            );
        }

        return "admin/announcements";
    }

    // Thêm thông báo
    @PostMapping("/create")
    public String createAnnouncement(
            @Valid @ModelAttribute("announcementRequest")
            AdminAnnouncementRequest request,
            BindingResult bindingResult,
            Model model,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            prepareList(model, null);
            model.addAttribute("formMode", "create");
            model.addAttribute("showAnnouncementModal", true);
            return "admin/announcements";
        }

        try {
            announcementService.createAnnouncement(
                    request.getTitle(),
                    request.getMessage(),
                    request.getType(),
                    principal.getName()
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Thêm thông báo thành công!"
            );

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/admin/announcements";
    }

    // Cập nhật thông báo
    @PostMapping("/edit/{id}")
    public String updateAnnouncement(
            @PathVariable Long id,
            @Valid @ModelAttribute("announcementRequest")
            AdminAnnouncementRequest request,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            prepareList(model, null);
            model.addAttribute("formMode", "edit");
            model.addAttribute("announcementId", id);
            model.addAttribute("showAnnouncementModal", true);
            return "admin/announcements";
        }

        try {
            announcementService.updateAnnouncement(
                    id,
                    request.getTitle(),
                    request.getMessage(),
                    request.getType()
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Cập nhật thông báo thành công!"
            );

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/admin/announcements";
    }

    // Xóa thông báo
    @PostMapping("/delete/{id}")
    public String deleteAnnouncement(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        try {
            announcementService.deleteAnnouncement(id);

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Xóa thông báo thành công!"
            );

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/admin/announcements";
    }
    @GetMapping("/create")
    public String showCreateForm(Model model) {

        prepareList(model, null);

        model.addAttribute("announcementRequest",
                new AdminAnnouncementRequest());

        model.addAttribute("formMode", "create");

        model.addAttribute("showAnnouncementModal", true);

        return "admin/announcements";
    }
}
