package com.vn.financemanage.service;

import com.vn.financemanage.entity.Category;
import com.vn.financemanage.repository.CategoryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    @Value("${app.category.upload.dir}")
    private String categoryUploadDir;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }


    // =========================================================
    // READ - LẤY TẤT CẢ
    // =========================================================

    public List<Category> getAllCategories() {

        return categoryRepository.findAllByOrderByIdDesc();
    }


    // =========================================================
    // READ - LẤY 1 CATEGORY
    // =========================================================

    public Category getCategory(Long id) {

        return categoryRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Không tìm thấy danh mục"
                        )
                );
    }


    // =========================================================
    // CREATE
    // =========================================================

    public void createCategory(
            String name,
            String type,
            MultipartFile iconFile,
            String color
    ) {

        validate(name, type, color);
        if (categoryRepository.existsByNameIgnoreCaseAndType(
                name.trim(), type)) {

        throw new IllegalArgumentException(
                "Tên danh mục đã tồn tại trong loại này"
        );
        }

        Category category = new Category();

        category.setName(name.trim());
        category.setType(type);
        category.setColor(
                color == null || color.trim().isEmpty()
                        ? null
                        : color.trim()
        );

        // Category mới luôn ACTIVE
        category.setStatus("ACTIVE");


        // Upload icon nếu có
        if (iconFile != null && !iconFile.isEmpty()) {

            String fileName =
                    saveCategoryIcon(iconFile);

            category.setIconUrl(
                    "/uploads/categories/" + fileName
            );
        }


        categoryRepository.save(category);
    }


    // =========================================================
    // UPDATE
    // =========================================================

    public void updateCategory(
            Long id,
            String name,
            String type,
            MultipartFile iconFile,
            String color
    ) {

        validate(name, type, color);

        Category category =
                getCategory(id);
        if (categoryRepository.existsByNameIgnoreCaseAndTypeAndIdNot(
                name.trim(), type, id)) {

        throw new IllegalArgumentException(
                "Tên danh mục đã tồn tại trong loại này"
        );
        }

        category.setName(name.trim());
        category.setType(type);

        category.setColor(
                color == null || color.trim().isEmpty()
                        ? null
                        : color.trim()
        );


        // Chỉ thay icon nếu chọn file mới
        if (iconFile != null && !iconFile.isEmpty()) {

            String fileName =
                    saveCategoryIcon(iconFile);

            category.setIconUrl(
                    "/uploads/categories/" + fileName
            );
        }


        // Không thay đổi status

        categoryRepository.save(category);
    }


    // =========================================================
    // SOFT DELETE
    // =========================================================

    public void deleteCategory(Long id) {

        Category category =
                getCategory(id);

        category.setStatus("INACTIVE");

        categoryRepository.save(category);
    }


    // =========================================================
    // TOGGLE STATUS
    // =========================================================

    public void toggleStatus(Long id) {

        Category category =
                getCategory(id);

        if ("ACTIVE".equals(category.getStatus())) {

            category.setStatus("INACTIVE");

        } else {

            category.setStatus("ACTIVE");
        }

        categoryRepository.save(category);
    }


    // =========================================================
    // SAVE ICON
    // =========================================================

    private String saveCategoryIcon(
            MultipartFile file
    ) {

        // Kiểm tra file có phải hình ảnh
        String contentType =
                file.getContentType();

        if (contentType == null
                || !contentType.startsWith("image/")) {

            throw new IllegalArgumentException(
                    "File icon phải là hình ảnh"
            );
        }


        try {

            Path uploadPath =
                    Paths.get(categoryUploadDir)
                            .toAbsolutePath()
                            .normalize();

            Files.createDirectories(
                    uploadPath
            );


            String originalFileName =
                    file.getOriginalFilename();

            String extension = "";


            if (originalFileName != null
                    && originalFileName.contains(".")) {

                extension =
                        originalFileName.substring(
                                originalFileName.lastIndexOf(".")
                        );
            }


            String fileName =
                    UUID.randomUUID()
                            .toString()
                            .replace("-", "")
                    + extension;


            Path filePath =
                    uploadPath.resolve(fileName);


            Files.copy(
                    file.getInputStream(),
                    filePath,
                    StandardCopyOption.REPLACE_EXISTING
            );


            return fileName;

        } catch (IOException e) {

            throw new RuntimeException(
                    "Không thể lưu icon danh mục",
                    e
            );
        }
    }


    // =========================================================
    // VALIDATE
    // =========================================================

    private void validate(
            String name,
            String type,
            String color
    ) {

        if (name == null
                || name.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Tên danh mục không được để trống"
            );
        }


        if (name.trim().length() > 100) {

            throw new IllegalArgumentException(
                    "Tên danh mục không được vượt quá 100 ký tự"
            );
        }


        if (!"EXPENSE".equals(type)
                && !"INCOME".equals(type)) {

            throw new IllegalArgumentException(
                    "Loại danh mục không hợp lệ"
            );
        }


        if (color != null
                && !color.trim().isEmpty()
                && !color.matches(
                        "^#[0-9A-Fa-f]{6}$"
                )) {

            throw new IllegalArgumentException(
                    "Mã màu không hợp lệ"
            );
        }
    }
}