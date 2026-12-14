package com.spendwise.service;

import com.spendwise.dto.category.CategoryCreateRequest;
import com.spendwise.dto.category.CategoryResponse;
import com.spendwise.dto.category.CategoryUpdateRequest;
import com.spendwise.entity.Category;
import com.spendwise.exception.ForbiddenException;
import com.spendwise.exception.ResourceNotFoundException;
import com.spendwise.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;

    /** Returns system categories (user_id IS NULL) + caller's custom categories. */
    public List<CategoryResponse> listCategories(Long userId) {
        return categoryRepository.findByUserIdIsNullOrUserId(userId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional
    public CategoryResponse createCategory(Long userId, CategoryCreateRequest req) {
        Category category = Category.builder()
                .userId(userId)
                .name(req.name())
                .icon(req.icon()  != null ? req.icon()  : "📁")
                .color(req.color() != null ? req.color() : "#6366f1")
                .build();
        return toResponse(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse updateCategory(Long userId, Long categoryId,
                                           CategoryUpdateRequest req) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        if (category.getUserId() == null) {
            throw new ForbiddenException("Cannot edit system categories");
        }
        if (!category.getUserId().equals(userId)) {
            throw new ForbiddenException("Cannot edit this category");
        }

        if (req.name()  != null) category.setName(req.name());
        if (req.icon()  != null) category.setIcon(req.icon());
        if (req.color() != null) category.setColor(req.color());

        return toResponse(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(Long userId, Long categoryId) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        if (category.getUserId() == null) {
            throw new ForbiddenException("Cannot delete system categories");
        }
        if (!category.getUserId().equals(userId)) {
            throw new ForbiddenException("Cannot delete this category");
        }

        // MySQL FK RESTRICT raises DataIntegrityViolationException if transactions exist
        // → caught by GlobalExceptionHandler → 409
        categoryRepository.delete(category);
    }

    // ── Mapper ────────────────────────────────────────────────

    CategoryResponse toResponse(Category c) {
        return new CategoryResponse(
                String.valueOf(c.getId()),
                c.getUserId() != null ? String.valueOf(c.getUserId()) : null,
                c.getName(), c.getIcon(), c.getColor()
        );
    }
}
