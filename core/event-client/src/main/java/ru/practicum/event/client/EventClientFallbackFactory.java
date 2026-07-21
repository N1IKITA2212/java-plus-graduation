package ru.practicum.event.client;

import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.practicum.common.exception.NotFoundException;
import ru.practicum.common.exception.ServiceUnavailableException;
import ru.practicum.event.dto.EventInternalDto;
import ru.practicum.event.dto.EventShortDto;

import java.util.List;

/**
 * A FallbackFactory (not a plain fallback bean) so a genuine 404 from event-service can be told
 * apart from event-service being unreachable: the former is a real "event doesn't exist" business
 * error and must stay a 404, the latter degrades per method (see below).
 */
@Slf4j
@Component
public class EventClientFallbackFactory implements FallbackFactory<EventClient> {

    @Override
    public EventClient create(Throwable cause) {
        return new EventClient() {

            @Override
            public EventInternalDto getEvent(Long id) {
                if (cause instanceof FeignException.NotFound) {
                    throw new NotFoundException("Event with id=" + id + " not found");
                }
                log.warn("event-service unavailable while fetching event id={}", id, cause);
                throw new ServiceUnavailableException("event-service is unavailable, cannot verify event id=" + id);
            }

            @Override
            public List<EventShortDto> getEvents(List<Long> ids) {
                log.warn("event-service unavailable, returning empty event list for ids={}", ids, cause);
                return List.of();
            }

            @Override
            public boolean existsByCategory(Long categoryId) {
                throw new ServiceUnavailableException(
                        "event-service is unavailable, cannot verify category id=" + categoryId + " is unused");
            }
        };
    }
}
