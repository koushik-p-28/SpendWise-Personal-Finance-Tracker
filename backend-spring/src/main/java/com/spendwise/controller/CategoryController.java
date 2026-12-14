package com.spendwise.controller;

import com.spendwise.dto.category.CategoryCreateRequest;
import com.spendwise.dto.category.CategoryResponse;
import com.spendwise.dto.category.CategoryUpdateRequest;
import com.spendwise.entity.User;
import com.spendwise.service.CategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping({"", "/"})
    public List<CategoryResponse> list(@AuthenticationPrincipal User user) {
        return categoryService.listCategories(user.getId());
    }

    @PostMapping({"", "/"})
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(@AuthenticationPrincipal User user,
                                   @Valid @RequestBody CategoryCreateRequest req) {
        return categoryService.createCategory(user.getId(), req);
    }

    @PutMapping({"/{id}", "/{id}/"})
    public CategoryResponse update(@AuthenticationPrincipal User user,
                                   @PathVariable Long id,
                                   @Valid @RequestBody CategoryUpdateRequest req) {
        return categoryService.updateCategory(user.getId(), id, req);
    }

    @DeleteMapping({"/{id}", "/{id}/"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User user,
                       @PathVariable Long id) {
        categoryService.deleteCategory(user.getId(), id);
    }
}
