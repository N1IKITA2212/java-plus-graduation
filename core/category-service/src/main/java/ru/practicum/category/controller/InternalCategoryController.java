package ru.practicum.category.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import ru.practicum.category.dto.CategoryDto;
import ru.practicum.category.service.CategoryService;

import java.util.List;

/**
 * Not exposed through the Gateway - reachable only service-to-service via Eureka/Feign.
 */
@RestController
@RequestMapping("/internal/categories")
@RequiredArgsConstructor
public class InternalCategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public List<CategoryDto> getCategories(@RequestParam("ids") List<Long> ids) {
        return categoryService.getCategoriesByIds(ids);
    }

    @GetMapping("/{id}/exists")
    public boolean existsCategory(@PathVariable("id") Long id) {
        return categoryService.existsCategory(id);
    }
}
