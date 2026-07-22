package ru.practicum.feature.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import ru.practicum.feature.dto.CategoryDto;

import java.util.List;

@FeignClient(name = "category-service", path = "/internal/categories", fallback = FeatureClientFallback.class)
public interface FeatureClient {

    @GetMapping
    List<CategoryDto> getCategories(@RequestParam("ids") List<Long> ids);

    @GetMapping("/{id}/exists")
    boolean existsCategory(@PathVariable("id") Long id);
}
