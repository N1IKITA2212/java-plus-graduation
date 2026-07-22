package ru.practicum.category.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import ru.practicum.category.dto.CategoryDto;

import java.util.List;

@FeignClient(name = "category-service", path = "/internal/categories", fallback = CategoryClientFallback.class)
public interface CategoryClient {

    @GetMapping
    List<CategoryDto> getCategories(@RequestParam("ids") List<Long> ids);

    @GetMapping("/{id}/exists")
    boolean existsCategory(@PathVariable("id") Long id);
}
