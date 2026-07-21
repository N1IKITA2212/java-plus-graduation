package ru.practicum.request.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import ru.practicum.request.dto.EventRequestStatusUpdateRequest;
import ru.practicum.request.dto.EventRequestStatusUpdateResult;
import ru.practicum.request.dto.ParticipationRequestDto;
import ru.practicum.request.service.RequestService;

import java.util.List;

/**
 * Lives here (not in event-service) because request lifecycle - limit counting, PENDING to
 * CONFIRMED/REJECTED transitions - is owned by whichever service owns the Request rows. The
 * Gateway routes /users/*&#47;events/*&#47;requests to this service, ahead of the broader
 * /users/*&#47;events/** route that goes to event-service.
 */
@RestController
@RequestMapping("/users/{userId}/events/{eventId}/requests")
@Validated

@RequiredArgsConstructor
@Slf4j
public class PrivateEventRequestsController {

    private final RequestService requestService;

    @PatchMapping
    public EventRequestStatusUpdateResult updateRequestStatuses(@PathVariable @Positive Long userId,
                                                                @PathVariable @Positive Long eventId,
                                                                @RequestBody @Valid EventRequestStatusUpdateRequest request) {
        log.info("Updating request statuses: userId={}, eventId={}", userId, eventId);
        return requestService.updateRequestStatuses(userId, eventId, request);
    }

    @GetMapping
    public List<ParticipationRequestDto> getEventRequests(@PathVariable Long userId, @PathVariable Long eventId) {
        log.info("Getting event requests: userId={}, eventId={}", userId, eventId);
        return requestService.getEventRequests(userId, eventId);
    }
}
