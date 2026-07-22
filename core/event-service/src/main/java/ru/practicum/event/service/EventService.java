package ru.practicum.event.service;

import jakarta.servlet.http.HttpServletRequest;
import ru.practicum.event.dto.*;

import java.util.List;

public interface EventService {

    List<EventFullDto> getEvents(SearchParamsAdmin searchParamsAdmin);

    List<EventShortDto> getEvents(SearchParams searchParams, HttpServletRequest request);

    List<EventShortDto> getUserEvents(Long userId, int from, int size);

    EventFullDto getEvent(Long id, HttpServletRequest request);

    EventFullDto getUserEvent(Long userId, Long eventId);

    EventFullDto createEvent(Long userId, NewEventDto newEventDto);

    EventFullDto updateEvent(Long eventId, UpdateEventAdminRequest updateEventAdminRequest);

    EventFullDto updateEvent(Long userId, Long eventId, UpdateEventUserRequest updateEventUserRequest);

    EventInternalDto getEventInternal(Long eventId);

    List<EventShortDto> getEventsInternal(List<Long> eventIds);

    boolean existsByCategory(Long categoryId);
}
