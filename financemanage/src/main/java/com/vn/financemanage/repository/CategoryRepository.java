package com.vn.financemanage.repository;

import com.vn.financemanage.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByOrderByIdDesc();

    List<Category> findByTypeOrderByNameAsc(String type);

    List<Category> findByStatusOrderByNameAsc(String status);

    List<Category> findByTypeAndStatusOrderByNameAsc(
            String type,
            String status
    );
    boolean existsByNameIgnoreCaseAndType(
        String name,
        String type
    );

    boolean existsByNameIgnoreCaseAndTypeAndIdNot(
            String name,
            String type,
            Long id
    );
}