package ru.practicum.request.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class RequestClientFallback implements RequestClient {

    @Override
    public Map<Long, Long> getConfirmedCounts(List<Long> eventIds) {
        log.warn("request-service unavailable, defaulting confirmed request counts to 0 for eventIds={}", eventIds);
        return Map.of();
    }
}
