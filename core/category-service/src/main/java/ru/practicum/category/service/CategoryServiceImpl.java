package ru.practicum.category.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.category.dto.CategoryDto;
import ru.practicum.category.dto.NewCategoryDto;
import ru.practicum.category.mapper.CategoryMapper;
import ru.practicum.category.model.Category;
import ru.practicum.category.repository.CategoryRepository;
import ru.practicum.common.exception.ConflictException;
import ru.practicum.common.exception.NotFoundException;
import ru.practicum.event.client.EventClient;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryMapper categoryMapper;
    private final EventClient eventClient;

    @Override
    @Transactional
    public CategoryDto createCategory(NewCategoryDto newCategoryDto) {
        validateCategoryNameExists(newCategoryDto.getName());
        Category categoryToCreate = categoryMapper.mapToCategory(newCategoryDto);
        Category createdCategory = categoryRepository.save(categoryToCreate);
        return categoryMapper.mapToResponseDto(createdCategory);
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryDto getCategoryById(Long id) {
        Category existingCategory = getCategoryOrThrow(id);
        return categoryMapper.mapToResponseDto(existingCategory);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryDto> getCategories(Integer from, Integer size) {
        List<Category> existingCategories = categoryRepository.findAllWithOffset(from, size);
        return categoryMapper.mapToListResponseDto(existingCategories);
    }

    @Override
    @Transactional
    public CategoryDto updateCategory(Long id, NewCategoryDto newCategoryDto) {
        Category existingCategory = getCategoryOrThrow(id);
        String oldName = existingCategory.getName();
        String newName = newCategoryDto.getName();

        if (!newName.equals(oldName)) {
            validateCategoryNameExists(newCategoryDto.getName());
            existingCategory.setName(newCategoryDto.getName());
        }

        return categoryMapper.mapToResponseDto(existingCategory);
    }

    @Override
    @Transactional
    public void deleteCategory(Long id) {
        if (eventClient.existsByCategory(id))
            throw new ConflictException("Category " + id + " is attached to existing events and cannot be removed");

        categoryRepository.deleteById(id);
    }

    @Override
    public List<CategoryDto> getCategoriesByIds(List<Long> ids) {
        return categoryMapper.mapToListResponseDto(categoryRepository.findAllByIdIn(ids));
    }

    @Override
    public boolean existsCategory(Long id) {
        return categoryRepository.existsById(id);
    }

    private void validateCategoryNameExists(String name) {
        if (categoryRepository.existsByName(name)) {
            throw new ConflictException("Category with name=" + name + " already exists");
        }
    }

    private Category getCategoryOrThrow(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() ->
                        new NotFoundException("Category with id=" + id + " not found"));
    }
}
