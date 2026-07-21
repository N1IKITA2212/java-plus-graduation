package ru.practicum.event.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import ru.practicum.event.dto.EventInternalDto;
import ru.practicum.event.dto.EventShortDto;
import ru.practicum.event.service.EventService;

import java.util.List;

/**
 * Not exposed through the Gateway - reachable only service-to-service via Eureka/Feign.
 */
@RestController
@RequestMapping("/internal/events")
@RequiredArgsConstructor
public class InternalEventController {

    private final EventService eventService;

    @GetMapping("/{id}")
    public EventInternalDto getEvent(@PathVariable("id") Long id) {
        return eventService.getEventInternal(id);
    }

    @GetMapping
    public List<EventShortDto> getEvents(@RequestParam("ids") List<Long> ids) {
        return eventService.getEventsInternal(ids);
    }

    @GetMapping("/by-category/{categoryId}/exists")
    public boolean existsByCategory(@PathVariable("categoryId") Long categoryId) {
        return eventService.existsByCategory(categoryId);
    }
}
