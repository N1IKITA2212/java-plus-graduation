package ru.practicum.category.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.practicum.category.dto.CategoryDto;
import ru.practicum.common.exception.ServiceUnavailableException;

import java.util.List;

@Slf4j
@Component
public class CategoryClientFallback implements CategoryClient {

    @Override
    public List<CategoryDto> getCategories(List<Long> ids) {
        log.warn("category-service unavailable, returning placeholder categories for ids={}", ids);
        return ids.stream()
                .map(id -> CategoryDto.builder().id(id).name("Unavailable").build())
                .toList();
    }

    @Override
    public boolean existsCategory(Long id) {
        throw new ServiceUnavailableException("category-service is unavailable, cannot verify category id=" + id);
    }
}
