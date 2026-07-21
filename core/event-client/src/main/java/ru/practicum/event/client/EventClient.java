package ru.practicum.event.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import ru.practicum.event.dto.EventInternalDto;
import ru.practicum.event.dto.EventShortDto;

import java.util.List;

@FeignClient(name = "event-service", path = "/internal/events", fallbackFactory = EventClientFallbackFactory.class)
public interface EventClient {

    @GetMapping("/{id}")
    EventInternalDto getEvent(@PathVariable("id") Long id);

    @GetMapping
    List<EventShortDto> getEvents(@RequestParam("ids") List<Long> ids);

    @GetMapping("/by-category/{categoryId}/exists")
    boolean existsByCategory(@PathVariable("categoryId") Long categoryId);
}
