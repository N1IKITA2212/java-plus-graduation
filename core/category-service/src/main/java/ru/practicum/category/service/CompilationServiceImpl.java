package ru.practicum.category.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.category.dto.CompilationDto;
import ru.practicum.category.dto.NewCompilationDto;
import ru.practicum.category.dto.UpdateCompilationRequest;
import ru.practicum.category.mapper.CompilationMapper;
import ru.practicum.category.model.Compilation;
import ru.practicum.category.repository.CompilationRepository;
import ru.practicum.common.exception.NotFoundException;
import ru.practicum.common.util.PaginationUtil;
import ru.practicum.event.client.EventClient;
import ru.practicum.event.dto.EventShortDto;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CompilationServiceImpl implements CompilationService {
    private final CompilationRepository compilationRepository;
    private final CompilationMapper compilationMapper;
    private final EventClient eventClient;

    @Override
    @Transactional
    public CompilationDto createCompilation(NewCompilationDto newCompilationDto) {
        Set<Long> eventIds = newCompilationDto.getEvents() != null ? newCompilationDto.getEvents() : Set.of();

        Compilation compilation = compilationMapper.fromNewCompilationDto(newCompilationDto, eventIds);
        compilationRepository.save(compilation);

        return compilationMapper.toCompilationDto(compilation, fetchEvents(eventIds));
    }

    @Override
    @Transactional
    public void deleteCompilation(Long compilationId) {
        if (compilationRepository.findById(compilationId).isEmpty()) {
            throw new NotFoundException("Подборка с id " + compilationId + " не найдена");
        }
        compilationRepository.deleteById(compilationId);
    }

    @Override
    @Transactional
    public CompilationDto updateCompilation(UpdateCompilationRequest updateCompilationRequest,
                                            Long compilationId) {
        Compilation compilation = compilationRepository.findById(compilationId)
                .orElseThrow(() -> new NotFoundException("Подборка с id " + compilationId + " не найдена"));

        compilationMapper.applyPatch(updateCompilationRequest, compilation, updateCompilationRequest.getEvents());

        return compilationMapper.toCompilationDto(compilation, fetchEvents(compilation.getEventIds()));
    }

    @Override
    public CompilationDto getCompilationById(Long compilationId) {
        Compilation compilation = compilationRepository.findById(compilationId)
                .orElseThrow(() -> new NotFoundException("Подборка с id " + compilationId + " не найдена"));
        return compilationMapper.toCompilationDto(compilation, fetchEvents(compilation.getEventIds()));
    }

    @Override
    public List<CompilationDto> getAllCompilations(int from, int size, Boolean pinned) {
        Pageable pageable = PaginationUtil.createPageRequest(from, size);

        List<Long> ids = compilationRepository.findIds(pinned, pageable);
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, Compilation> byId = compilationRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Compilation::getId, c -> c));
        List<Compilation> compilations = ids.stream().map(byId::get).toList();

        // One bulk event-service call for the whole page instead of one per compilation.
        Set<Long> allEventIds = compilations.stream()
                .flatMap(c -> Optional.ofNullable(c.getEventIds()).orElse(Set.of()).stream())
                .collect(Collectors.toSet());
        Map<Long, EventShortDto> eventsById = allEventIds.isEmpty()
                ? Map.of()
                : eventClient.getEvents(new ArrayList<>(allEventIds)).stream()
                        .collect(Collectors.toMap(EventShortDto::getId, e -> e));

        return compilations.stream()
                .map(compilation -> compilationMapper.toCompilationDto(compilation, eventsOf(compilation, eventsById)))
                .toList();
    }

    private Set<EventShortDto> fetchEvents(Set<Long> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(eventClient.getEvents(new ArrayList<>(eventIds)));
    }

    private Set<EventShortDto> eventsOf(Compilation compilation, Map<Long, EventShortDto> eventsById) {
        Set<Long> ids = compilation.getEventIds();
        if (ids == null || ids.isEmpty()) {
            return Set.of();
        }
        return ids.stream()
                .map(eventsById::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }
}
