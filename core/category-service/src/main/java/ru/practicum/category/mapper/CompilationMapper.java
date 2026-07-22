package ru.practicum.category.mapper;

import org.springframework.stereotype.Component;
import ru.practicum.category.dto.CompilationDto;
import ru.practicum.category.dto.NewCompilationDto;
import ru.practicum.category.dto.UpdateCompilationRequest;
import ru.practicum.category.model.Compilation;
import ru.practicum.event.dto.EventShortDto;

import java.util.Set;

@Component
public class CompilationMapper {

    public CompilationDto toCompilationDto(Compilation compilation, Set<EventShortDto> events) {
        CompilationDto compilationDto = new CompilationDto();
        compilationDto.setId(compilation.getId());
        compilationDto.setPinned(compilation.getPinned());
        compilationDto.setTitle(compilation.getTitle());
        compilationDto.setEvents(events);
        return compilationDto;
    }

    public Compilation fromNewCompilationDto(NewCompilationDto newCompilationDto, Set<Long> eventIds) {
        Compilation compilation = new Compilation();
        compilation.setTitle(newCompilationDto.getTitle());
        compilation.setPinned(newCompilationDto.getPinned() != null ? newCompilationDto.getPinned() : false);
        compilation.setEventIds(eventIds);
        return compilation;
    }

    public void applyPatch(UpdateCompilationRequest updateCompilationRequest,
                           Compilation compilation, Set<Long> eventIds) {
        if (updateCompilationRequest.getTitle() != null) {
            compilation.setTitle(updateCompilationRequest.getTitle());
        }
        if (updateCompilationRequest.getPinned() != null) {
            compilation.setPinned(updateCompilationRequest.getPinned());
        }
        if (eventIds != null) {
            compilation.setEventIds(eventIds);
        }
    }
}
