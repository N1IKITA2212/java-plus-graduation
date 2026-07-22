package ru.practicum.request.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.practicum.common.exception.ServiceUnavailableException;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class RequestClientFallback implements RequestClient {

    @Override
    public Map<Long, Long> getConfirmedCounts(List<Long> eventIds) {
        throw new ServiceUnavailableException("request-service is unavailable, cannot verify confirmed request counts for eventIds=" + eventIds);
    }
}
