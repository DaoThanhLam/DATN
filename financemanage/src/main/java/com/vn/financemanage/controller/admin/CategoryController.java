package com.vn.financemanage.controller.admin;

import com.vn.financemanage.entity.Category;
import com.vn.financemanage.service.CategoryService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.multipart.MultipartFile;

@Controller
@RequestMapping("/admin/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(
            CategoryService categoryService
    ) {
        this.categoryService = categoryService;
    }


    // =====================================================
    // GET /admin/categories
    // DANH SÁCH CATEGORY
    // =====================================================

   @GetMapping
        public String categories(Model model) {

        model.addAttribute(
                "categories",
                categoryService.getAllCategories()
        );

        // Không ghi đè dữ liệu khi thêm danh mục bị lỗi
        if (!model.containsAttribute("category")) {
                model.addAttribute("category", new Category());
        }

        if (!model.containsAttribute("modalMode")) {
                model.addAttribute("modalMode", "none");
        }

        return "admin/category";
        }


    // =====================================================
    // GET /admin/categories/create
    // MỞ FORM THÊM
    // =====================================================

    @GetMapping("/create")
    public String createForm(
            Model model
    ) {

        model.addAttribute(
                "categories",
                categoryService.getAllCategories()
        );

        model.addAttribute(
                "category",
                new Category()
        );

        model.addAttribute(
                "modalMode",
                "create"
        );

        return "admin/category";
    }


    // =====================================================
    // POST /admin/categories/create
    // LƯU CATEGORY
    // =====================================================

        @PostMapping("/create")
        public String create(
                @RequestParam String name,
                @RequestParam String type,
                @RequestParam(required = false)
                MultipartFile iconFile,
                @RequestParam(required = false)
                String color,
                Model model,
                RedirectAttributes redirectAttributes
        ) {

        try {

                categoryService.createCategory(
                        name,
                        type,
                        iconFile,
                        color
                );

                redirectAttributes.addFlashAttribute(
                        "successMessage",
                        "Thêm danh mục thành công!"
                );

                return "redirect:/admin/categories";

        } catch (IllegalArgumentException e) {

                Category category = new Category();
                category.setName(name);
                category.setType(type);
                category.setColor(color);

                model.addAttribute(
                        "categories",
                        categoryService.getAllCategories()
                );

                model.addAttribute("category", category);
                model.addAttribute("modalMode", "create");
                model.addAttribute("errorMessage", e.getMessage());

                return "admin/category";
        }
        }


    // =====================================================
    // GET /admin/categories/edit/{id}
    // MỞ FORM SỬA
    // =====================================================

    @GetMapping("/edit/{id}")
    public String editForm(
            @PathVariable Long id,
            Model model
    ) {

        model.addAttribute(
                "categories",
                categoryService.getAllCategories()
        );

        Category category =
                categoryService.getCategory(id);

        model.addAttribute(
                "category",
                category
        );

        model.addAttribute(
                "modalMode",
                "edit"
        );

        return "admin/category";
    }


    // =====================================================
    // POST /admin/categories/edit/{id}
    // CẬP NHẬT
    // =====================================================

   @PostMapping("/edit/{id}")
        public String edit(
                @PathVariable Long id,
                @RequestParam String name,
                @RequestParam String type,
                @RequestParam(required = false)
                MultipartFile iconFile,
                @RequestParam(required = false)
                String color,
                Model model,
                RedirectAttributes redirectAttributes
        ) {

        try {

                categoryService.updateCategory(
                        id,
                        name,
                        type,
                        iconFile,
                        color
                );

                redirectAttributes.addFlashAttribute(
                        "successMessage",
                        "Cập nhật danh mục thành công!"
                );

                return "redirect:/admin/categories";

        } catch (IllegalArgumentException e) {

                Category category =
                        categoryService.getCategory(id);

                category.setName(name);
                category.setType(type);
                category.setColor(color);

                model.addAttribute(
                        "categories",
                        categoryService.getAllCategories()
                );

                model.addAttribute("category", category);
                model.addAttribute("modalMode", "edit");
                model.addAttribute("errorMessage", e.getMessage());

                return "admin/category";
        }
        }


    // =====================================================
    // POST /admin/categories/status/{id}
    // BẬT / TẮT
    // =====================================================

    @PostMapping("/status/{id}")
    public String toggleStatus(
            @PathVariable Long id
    ) {

        categoryService.toggleStatus(id);

        return "redirect:/admin/categories";
    }


    // =====================================================
    // POST /admin/categories/delete/{id}
    // SOFT DELETE
    // =====================================================

    @PostMapping("/delete/{id}")
    public String delete(
            @PathVariable Long id
    ) {

        categoryService.deleteCategory(id);

        return "redirect:/admin/categories";
    }
}