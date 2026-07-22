package ru.practicum.category.service;

import ru.practicum.category.dto.CompilationDto;
import ru.practicum.category.dto.NewCompilationDto;
import ru.practicum.category.dto.UpdateCompilationRequest;

import java.util.List;

public interface CompilationService {

    CompilationDto createCompilation(NewCompilationDto newCompilationDto);

    void deleteCompilation(Long compilationId);

    CompilationDto updateCompilation(UpdateCompilationRequest updateCompilationRequest, Long compilationId);

    CompilationDto getCompilationById(Long compilationId);

    List<CompilationDto> getAllCompilations(int from, int size, Boolean pinned);
}
