package ru.practicum.request.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.common.exception.ConflictException;
import ru.practicum.common.exception.NotFoundException;
import ru.practicum.event.client.EventClient;
import ru.practicum.event.dto.EventInternalDto;
import ru.practicum.event.dto.EventState;
import ru.practicum.request.dto.EventRequestStatusUpdateRequest;
import ru.practicum.request.dto.EventRequestStatusUpdateResult;
import ru.practicum.request.dto.ParticipationRequestDto;
import ru.practicum.request.mapper.RequestMapper;
import ru.practicum.request.model.Request;
import ru.practicum.request.model.RequestStatus;
import ru.practicum.request.repository.RequestRepository;
import ru.practicum.user.client.UserClient;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RequestServiceImpl implements RequestService {

    private final RequestMapper requestMapper;
    private final RequestRepository requestRepository;
    private final UserClient userClient;
    private final EventClient eventClient;

    @Override
    @Transactional
    public ParticipationRequestDto createRequest(Long userId, Long eventId) {

        if (!userClient.existsUser(userId)) {
            throw new NotFoundException("User with id=" + userId + " not found");
        }

        EventInternalDto event = eventClient.getEvent(eventId);

        if (event.getInitiatorId().equals(userId)) {
            throw new ConflictException("Initiator cannot request participation in own event");
        }

        if (event.getState() != EventState.PUBLISHED) {
            throw new ConflictException("Cannot participate in unpublished event");
        }

        if (requestRepository.existsByRequesterIdAndEventId(userId, eventId)) {
            throw new ConflictException("Duplicate participation request");
        }

        Integer limit = event.getParticipantLimit();
        boolean unlimited = (limit == null || limit == 0);

        if (!unlimited) {
            long confirmed = requestRepository.countByEventIdAndStatus(eventId, RequestStatus.CONFIRMED);

            if (confirmed >= limit) {
                throw new ConflictException("Participant limit reached");
            }
        }

        boolean moderationRequired = Boolean.TRUE.equals(event.getRequestedModeration());

        RequestStatus status = (unlimited || !moderationRequired)
                ? RequestStatus.CONFIRMED
                : RequestStatus.PENDING;

        Request request = Request.builder()
                .eventId(eventId)
                .requesterId(userId)
                .created(LocalDateTime.now())
                .status(status)
                .build();

        Request saved = requestRepository.save(request);

        return requestMapper.mapToParticipationRequestDto(saved);
    }

    @Override
    public List<ParticipationRequestDto> getUserRequests(Long userId) {
        if (!userClient.existsUser(userId)) {
            throw new NotFoundException("User with id=" + userId + " not found");
        }

        List<Request> existingRequests = requestRepository.findAllByRequesterId(userId);
        return requestMapper.mapToListParticipationRequestDto(existingRequests);
    }

    @Override
    @Transactional
    public ParticipationRequestDto cancelRequest(Long userId, Long requestId) {
        Request request = requestRepository.findById(requestId)
                .orElseThrow(() -> new NotFoundException("Request with id=" + requestId + " not found"));

        if (!userClient.existsUser(userId)) {
            throw new NotFoundException("User with id=" + userId + " not found");
        }
        if (!request.getRequesterId().equals(userId)) {
            throw new ConflictException("User cannot cancel request of another user");
        }

        request.setStatus(RequestStatus.CANCELED);
        return requestMapper.mapToParticipationRequestDto(request);
    }

    @Override
    @Transactional
    public EventRequestStatusUpdateResult updateRequestStatuses(Long userId, Long eventId,
                                                                EventRequestStatusUpdateRequest dto) {
        if (!userClient.existsUser(userId)) {
            throw new NotFoundException("User with id=" + userId + " not found");
        }

        EventInternalDto event = eventClient.getEvent(eventId);

        if (!event.getInitiatorId().equals(userId)) {
            throw new ConflictException("User is not the initiator of the event");
        }

        List<Long> requestIds = dto.getRequestIds();
        if (requestIds == null || requestIds.isEmpty()) {
            return EventRequestStatusUpdateResult.builder()
                    .confirmedRequests(List.of())
                    .rejectedRequests(List.of())
                    .build();
        }

        List<Request> requests = requestRepository.findAllById(requestIds);

        if (requests.size() != requestIds.size()) {
            throw new NotFoundException("Some participation requests were not found");
        }

        boolean hasForeignEvent = requests.stream()
                .anyMatch(r -> !r.getEventId().equals(eventId));
        if (hasForeignEvent) {
            throw new ConflictException("Some requests do not belong to event id=" + eventId);
        }

        boolean hasNotPending = requests.stream()
                .anyMatch(r -> r.getStatus() != RequestStatus.PENDING);
        if (hasNotPending) {
            throw new ConflictException("Only PENDING requests can be updated");
        }

        RequestStatus targetStatus = dto.getStatus();
        if (targetStatus != RequestStatus.CONFIRMED && targetStatus != RequestStatus.REJECTED) {
            throw new ConflictException("Only CONFIRMED/REJECTED are allowed");
        }

        if (targetStatus == RequestStatus.REJECTED) {
            requests.forEach(r -> r.setStatus(RequestStatus.REJECTED));
            List<Request> saved = requestRepository.saveAll(requests);

            List<ParticipationRequestDto> toResponse = requestMapper.mapToListParticipationRequestDto(saved);
            return EventRequestStatusUpdateResult.builder()
                    .confirmedRequests(List.of())
                    .rejectedRequests(toResponse)
                    .build();
        }

        Integer limit = event.getParticipantLimit();
        if (limit != null && limit > 0) {
            long alreadyConfirmed = requestRepository.countByEventIdAndStatus(eventId, RequestStatus.CONFIRMED);
            long available = limit - alreadyConfirmed;

            if (available <= 0) {
                throw new ConflictException("Participant limit reached");
            }

            List<Request> toConfirm = new ArrayList<>();
            List<Request> toReject = new ArrayList<>();

            for (Request r : requests) {
                if (available > 0) {
                    r.setStatus(RequestStatus.CONFIRMED);
                    toConfirm.add(r);
                    available--;
                } else {
                    r.setStatus(RequestStatus.REJECTED);
                    toReject.add(r);
                }
            }

            requestRepository.saveAll(requests);

            long confirmedNow = toConfirm.size();
            long totalConfirmed = alreadyConfirmed + confirmedNow;
            if (totalConfirmed >= limit) {
                List<Request> pending = requestRepository.findAllByEventIdAndStatus(eventId, RequestStatus.PENDING);

                pending.forEach(r -> r.setStatus(RequestStatus.REJECTED));
                requestRepository.saveAll(pending);
            }

            return EventRequestStatusUpdateResult.builder()
                    .confirmedRequests(requestMapper.mapToListParticipationRequestDto(toConfirm))
                    .rejectedRequests(requestMapper.mapToListParticipationRequestDto(toReject))
                    .build();
        }

        requests.forEach(r -> r.setStatus(RequestStatus.CONFIRMED));
        List<Request> saved = requestRepository.saveAll(requests);

        return EventRequestStatusUpdateResult.builder()
                .confirmedRequests(requestMapper.mapToListParticipationRequestDto(saved))
                .rejectedRequests(List.of())
                .build();
    }

    @Override
    public List<ParticipationRequestDto> getEventRequests(Long userId, Long eventId) {
        EventInternalDto event = eventClient.getEvent(eventId);

        if (!event.getInitiatorId().equals(userId)) {
            throw new ConflictException("User is not the initiator of the event");
        }

        List<Request> requests = requestRepository.findAllByEventId(eventId);
        return requestMapper.mapToListParticipationRequestDto(requests);
    }

    @Override
    public Map<Long, Long> getConfirmedCounts(List<Long> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return Map.of();
        }
        List<Long> confirmedEventIds = requestRepository.findEventIdsByEventIdInAndStatus(eventIds, RequestStatus.CONFIRMED);
        return confirmedEventIds.stream()
                .collect(Collectors.groupingBy(id -> id, Collectors.counting()));
    }
}
