package ru.practicum.event.service;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.common.exception.BadRequestException;
import ru.practicum.common.exception.ConflictException;
import ru.practicum.common.exception.NotFoundException;
import ru.practicum.common.util.PaginationUtil;
import ru.practicum.event.dto.*;
import ru.practicum.event.mapper.EventMapper;
import ru.practicum.event.model.Event;
import ru.practicum.event.model.EventState;
import ru.practicum.event.repository.EventRepository;
import ru.practicum.feature.client.FeatureClient;
import ru.practicum.feature.dto.CategoryDto;
import ru.practicum.request.client.RequestClient;
import ru.practicum.stats.client.StatsClient;
import ru.practicum.stats.dto.StatRequestDto;
import ru.practicum.stats.dto.StatResponseDto;
import ru.practicum.user.client.UserClient;
import ru.practicum.user.dto.UserShortDto;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static ru.practicum.event.repository.EventRepository.Specs.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final EventMapper eventMapper;
    private final StatsClient statsClient;
    private final UserClient userClient;
    private final FeatureClient featureClient;
    private final RequestClient requestClient;

    @Value("${app.name}")
    private String app;

    @Override
    public List<EventFullDto> getEvents(SearchParamsAdmin searchParamsAdmin) {

        Pageable pr = PaginationUtil.createPageRequest(searchParamsAdmin.getFrom(), searchParamsAdmin.getSize());

        Specification<Event> spec = Specification.where(null);

        if (searchParamsAdmin.getUsers() != null && !searchParamsAdmin.getUsers().isEmpty()) {
            spec = spec.and(inInitiators(searchParamsAdmin.getUsers()));
        }

        if (searchParamsAdmin.getStates() != null && !searchParamsAdmin.getStates().isEmpty()) {
            spec = spec.and(inStates(searchParamsAdmin.getStates()));
        }

        if (searchParamsAdmin.getCategories() != null && !searchParamsAdmin.getCategories().isEmpty()) {
            spec = spec.and(inCategories(searchParamsAdmin.getCategories()));
        }

        if (searchParamsAdmin.getRangeStart() != null && searchParamsAdmin.getRangeEnd() != null) {
            spec = spec.and(betweenTime(searchParamsAdmin.getRangeStart(), searchParamsAdmin.getRangeEnd()));
        } else {
            spec = spec.and(afterNow());
        }

        List<Event> events = eventRepository.findAll(spec, pr).getContent();

        enrichEvents(events);

        return toFullDtoList(events);
    }

    @Override
    public List<EventShortDto> getEvents(SearchParams searchParams, HttpServletRequest request) {
        Specification<Event> specification = Specification.where(byState(EventState.PUBLISHED));

        if (searchParams.getText() != null) {
            specification = specification.and(byAnnotationOrDescription(searchParams.getText()));
        }
        if (searchParams.getPaid() != null) {
            specification = specification.and(byPaid(searchParams.getPaid()));
        }
        if (searchParams.getCategories() != null && !searchParams.getCategories().isEmpty()) {
            specification = specification.and(inCategories(searchParams.getCategories()));
        }
        if (searchParams.getRangeStart() != null && searchParams.getRangeEnd() != null) {
            specification = specification.and(betweenTime(searchParams.getRangeStart(), searchParams.getRangeEnd()));
        } else {
            specification = specification.and(afterNow());
        }

        List<Event> events;

        if (Boolean.TRUE.equals(searchParams.getOnlyAvailable())) {
            // Availability depends on confirmedRequests, which now lives in request-service, so it
            // can't be pushed down into the DB query - fetch every match, enrich, then filter+page.
            List<Event> allMatching = eventRepository.findAll(specification);
            enrichEvents(allMatching);
            events = allMatching.stream()
                    .filter(e -> e.getParticipantLimit() == null || e.getParticipantLimit() == 0
                            || e.getConfirmedRequests() < e.getParticipantLimit())
                    .sorted(Comparator.comparing(Event::getId))
                    .skip(searchParams.getFrom())
                    .limit(searchParams.getSize())
                    .toList();
        } else {
            Pageable pr = PaginationUtil.createPageRequest(searchParams.getFrom(), searchParams.getSize());
            events = eventRepository.findAll(specification, pr).getContent();
            enrichEvents(events);
        }

        hit(app, request);

        return toShortDtoList(events);
    }

    @Override
    public List<EventShortDto> getUserEvents(Long userId, int from, int size) {
        Pageable pr = PaginationUtil.createPageRequest(from, size);

        List<Event> events = eventRepository.findAllByInitiatorId(userId, pr);

        enrichEvents(events);

        return toShortDtoList(events);
    }

    @Override
    public EventFullDto getEvent(Long id, HttpServletRequest request) {
        Event event = eventRepository.findByIdAndStateIs(id, EventState.PUBLISHED)
                .orElseThrow(() -> new NotFoundException("Public event with id " + id + " not found"));

        enrichEvents(List.of(event));

        hit(app, request);

        return toFullDto(event);
    }

    @Override
    public EventFullDto getUserEvent(Long userId, Long eventId) {
        Event event = eventRepository.findByIdAndInitiatorId(eventId, userId)
                .orElseThrow(() -> new NotFoundException("Event with id " + eventId + " and initiator id " + userId +
                        " not found"));

        enrichEvents(List.of(event));

        return toFullDto(event);
    }

    @Override
    @Transactional(readOnly = false)
    public EventFullDto createEvent(Long userId, NewEventDto newEventDto) {
        if (!featureClient.existsCategory(newEventDto.getCategory())) {
            throw new NotFoundException("Category with id " + newEventDto.getCategory() + " not found");
        }

        if (!userClient.existsUser(userId)) {
            throw new NotFoundException("User with id " + userId + " not found");
        }

        if (!newEventDto.getEventDate().isAfter(LocalDateTime.now().plusHours(2)))
            throw new BadRequestException("Event date cannot be earlier than two hours from now");

        Event event = Event.builder()
                .annotation(newEventDto.getAnnotation())
                .title(newEventDto.getTitle())
                .eventDate(newEventDto.getEventDate())
                .description(newEventDto.getDescription())
                .location(newEventDto.getLocation())
                .paid(newEventDto.getPaid())
                .participantLimit(newEventDto.getParticipantLimit())
                .requestedModeration(newEventDto.getRequestModeration())
                .categoryId(newEventDto.getCategory())
                .createdOn(LocalDateTime.now())
                .state(EventState.PENDING)
                .initiatorId(userId)
                .build();

        log.info("Creating event: {}", event);

        Event saved = eventRepository.save(event);
        enrichEvents(List.of(saved));
        return toFullDto(saved);
    }

    @Override
    @Transactional(readOnly = false)
    public EventFullDto updateEvent(Long eventId, UpdateEventAdminRequest updateEventAdminRequest) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Event with id " + eventId + " not found"));

        if (!event.getState().equals(EventState.PENDING))
            throw new ConflictException("Event can only be published or rejected if it is in the pending state");

        if (updateEventAdminRequest.getAnnotation() != null)
            event.setAnnotation(updateEventAdminRequest.getAnnotation());

        if (updateEventAdminRequest.getCategory() != null) {
            if (!featureClient.existsCategory(updateEventAdminRequest.getCategory())) {
                throw new NotFoundException("Category with id " + updateEventAdminRequest.getCategory() + " not found");
            }
            event.setCategoryId(updateEventAdminRequest.getCategory());
        }

        if (updateEventAdminRequest.getDescription() != null)
            event.setDescription(updateEventAdminRequest.getDescription());

        if (updateEventAdminRequest.getEventDate() != null) {

            if (updateEventAdminRequest.getEventDate().isAfter(LocalDateTime.now().plusHours(1)))
                event.setEventDate(updateEventAdminRequest.getEventDate());
            else
                throw new BadRequestException("Event date cannot be earlier than one hour from now");

        } else if (!event.getEventDate().isAfter(LocalDateTime.now().plusHours(1))) {
            throw new BadRequestException("Event date cannot be earlier than one hour from now");
        }

        if (updateEventAdminRequest.getLocation() != null)
            event.setLocation(updateEventAdminRequest.getLocation());

        if (updateEventAdminRequest.getPaid() != null)
            event.setPaid(updateEventAdminRequest.getPaid());

        if (updateEventAdminRequest.getParticipantLimit() != null)
            event.setParticipantLimit(updateEventAdminRequest.getParticipantLimit());

        if (updateEventAdminRequest.getRequestModeration() != null)
            event.setRequestedModeration(updateEventAdminRequest.getRequestModeration());

        if (updateEventAdminRequest.getTitle() != null)
            event.setTitle(updateEventAdminRequest.getTitle());

        if (updateEventAdminRequest.getStateAction() != null) {
            switch (updateEventAdminRequest.getStateAction()) {
                case PUBLISH_EVENT: {
                    event.setState(EventState.PUBLISHED);
                    event.setPublishedOn(LocalDateTime.now());
                }
                break;
                case REJECT_EVENT:
                    event.setState(EventState.CANCELED);
                    break;
            }
        }

        enrichEvents(List.of(event));

        return toFullDto(event);
    }

    @Override
    @Transactional(readOnly = false)
    public EventFullDto updateEvent(Long userId, Long eventId, UpdateEventUserRequest updateEventUserRequest) {
        if (!userClient.existsUser(userId)) {
            throw new NotFoundException("User with id " + userId + " not found");
        }

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Event with id " + eventId + " not found"));

        if (!event.getInitiatorId().equals(userId))
            throw new ConflictException("User cannot update event that is not initiated by them");

        if (event.getState().equals(EventState.PUBLISHED))
            throw new ConflictException("Event cannot be updated once published");

        if (updateEventUserRequest.getAnnotation() != null)
            event.setAnnotation(updateEventUserRequest.getAnnotation());

        if (updateEventUserRequest.getCategory() != null) {
            if (!featureClient.existsCategory(updateEventUserRequest.getCategory())) {
                throw new NotFoundException("Category with id " + updateEventUserRequest.getCategory() + " not found");
            }
            event.setCategoryId(updateEventUserRequest.getCategory());
        }

        if (updateEventUserRequest.getDescription() != null)
            event.setDescription(updateEventUserRequest.getDescription());

        if (updateEventUserRequest.getEventDate() != null) {

            if (updateEventUserRequest.getEventDate().isAfter(LocalDateTime.now().plusHours(2)))
                event.setEventDate(updateEventUserRequest.getEventDate());
            else
                throw new BadRequestException("Event date cannot be earlier than two hours from now");

        } else if (!event.getEventDate().isAfter(LocalDateTime.now().plusHours(2))) {
            throw new BadRequestException("Event date cannot be earlier than two hours from now");
        }

        if (updateEventUserRequest.getLocation() != null)
            event.setLocation(updateEventUserRequest.getLocation());

        if (updateEventUserRequest.getPaid() != null)
            event.setPaid(updateEventUserRequest.getPaid());

        if (updateEventUserRequest.getParticipantLimit() != null)
            event.setParticipantLimit(updateEventUserRequest.getParticipantLimit());

        if (updateEventUserRequest.getRequestModeration() != null)
            event.setRequestedModeration(updateEventUserRequest.getRequestModeration());

        if (updateEventUserRequest.getTitle() != null)
            event.setTitle(updateEventUserRequest.getTitle());

        if (updateEventUserRequest.getStateAction() != null) {
            switch (updateEventUserRequest.getStateAction()) {
                case SEND_TO_REVIEW:
                    event.setState(EventState.PENDING);
                    break;
                case CANCEL_REVIEW:
                    event.setState(EventState.CANCELED);
                    break;
            }
        }

        enrichEvents(List.of(event));

        return toFullDto(event);
    }

    @Override
    public EventInternalDto getEventInternal(Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Event with id=" + eventId + " not found"));

        return EventInternalDto.builder()
                .id(event.getId())
                .initiatorId(event.getInitiatorId())
                .participantLimit(event.getParticipantLimit())
                .requestedModeration(event.getRequestedModeration())
                .state(event.getState())
                .eventDate(event.getEventDate())
                .build();
    }

    @Override
    public List<EventShortDto> getEventsInternal(List<Long> eventIds) {
        List<Event> events = eventRepository.findAllByIdIn(eventIds);
        enrichEvents(events);
        return toShortDtoList(events);
    }

    @Override
    public boolean existsByCategory(Long categoryId) {
        return eventRepository.existsByCategoryId(categoryId);
    }

    private void hit(String appName, HttpServletRequest request) {
        statsClient.hit(StatRequestDto.builder()
                .app(appName)
                .uri(request.getRequestURI())
                .ip(request.getRemoteAddr())
                .timestamp(LocalDateTime.now())
                .build());
    }

    private void enrichEvents(List<Event> events) {
        if (events == null || events.isEmpty())
            return;

        List<Long> eventIds = events.stream().map(Event::getId).toList();
        List<String> uris = eventIds.stream().map(id -> "/events/" + id).toList();

        List<StatResponseDto> stats = statsClient
                .getStats(LocalDateTime.of(2020, 1, 1, 0, 0),
                        LocalDateTime.of(2100, 1, 1, 0, 0), uris, true);

        Map<String, Long> statsMap = new HashMap<>();
        for (StatResponseDto stat : stats) {
            statsMap.put(stat.getUri(), stat.getHits());
        }

        Map<Long, Long> confirmedMap = requestClient.getConfirmedCounts(eventIds);

        for (Event event : events) {
            event.setViews(statsMap.getOrDefault("/events/" + event.getId(), 0L));
            event.setConfirmedRequests(confirmedMap.getOrDefault(event.getId(), 0L).intValue());
        }
    }

    private Map<Long, CategoryDto> resolveCategories(List<Event> events) {
        List<Long> ids = events.stream().map(Event::getCategoryId).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        return featureClient.getCategories(ids).stream()
                .collect(Collectors.toMap(CategoryDto::getId, c -> c));
    }

    private Map<Long, UserShortDto> resolveUsers(List<Event> events) {
        List<Long> ids = events.stream().map(Event::getInitiatorId).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        return userClient.getUsers(ids).stream()
                .collect(Collectors.toMap(UserShortDto::getId, u -> u));
    }

    private EventFullDto toFullDto(Event event) {
        return toFullDtoList(List.of(event)).getFirst();
    }

    private List<EventFullDto> toFullDtoList(List<Event> events) {
        Map<Long, CategoryDto> categories = resolveCategories(events);
        Map<Long, UserShortDto> users = resolveUsers(events);
        return events.stream()
                .map(e -> eventMapper.mapToEventFullDto(e, categories.get(e.getCategoryId()), users.get(e.getInitiatorId())))
                .toList();
    }

    private List<EventShortDto> toShortDtoList(List<Event> events) {
        Map<Long, CategoryDto> categories = resolveCategories(events);
        Map<Long, UserShortDto> users = resolveUsers(events);
        return events.stream()
                .map(e -> eventMapper.mapToEventShortDto(e, categories.get(e.getCategoryId()), users.get(e.getInitiatorId())))
                .toList();
    }
}
