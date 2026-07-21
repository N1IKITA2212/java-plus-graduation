package ru.practicum.feature.service;

import ru.practicum.feature.dto.CompilationDto;
import ru.practicum.feature.dto.NewCompilationDto;
import ru.practicum.feature.dto.UpdateCompilationRequest;

import java.util.List;

public interface CompilationService {

    CompilationDto createCompilation(NewCompilationDto newCompilationDto);

    void deleteCompilation(Long compilationId);

    CompilationDto updateCompilation(UpdateCompilationRequest updateCompilationRequest, Long compilationId);

    CompilationDto getCompilationById(Long compilationId);

    List<CompilationDto> getAllCompilations(int from, int size, Boolean pinned);
}
