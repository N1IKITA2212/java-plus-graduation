package ru.practicum.event.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;
import ru.practicum.event.model.EventState;

import java.time.LocalDateTime;

/**
 * Response body for GET /internal/events/{id} - matches request-client's EventInternalDto field
 * for field so Feign/Jackson deserializes it correctly on the caller's side.
 */
@Data
@Builder
public class EventInternalDto {

    private Long id;
    private Long initiatorId;
    private Integer participantLimit;
    private Boolean requestedModeration;
    private EventState state;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", shape = JsonFormat.Shape.STRING)
    private LocalDateTime eventDate;
}
