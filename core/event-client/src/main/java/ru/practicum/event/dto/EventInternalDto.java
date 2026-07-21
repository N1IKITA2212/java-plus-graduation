package ru.practicum.event.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Business-rule fields request-service needs to validate/confirm participation requests
 * without owning the Event table itself.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventInternalDto {

    private Long id;
    private Long initiatorId;
    private Integer participantLimit;
    private Boolean requestedModeration;
    private EventState state;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", shape = JsonFormat.Shape.STRING)
    private LocalDateTime eventDate;
}
