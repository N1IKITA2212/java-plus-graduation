package ru.practicum.stats.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import ru.practicum.stats.dto.StatRequestDto;
import ru.practicum.stats.dto.StatResponseDto;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class StatsClient {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DiscoveryClient discoveryClient;
    private final String statsServerId;

    public StatsClient(DiscoveryClient discoveryClient,
                       @Value("${stats-server.id:stats-server}") String statsServerId) {
        this.discoveryClient = discoveryClient;
        this.statsServerId = statsServerId;
    }

    public void hit(StatRequestDto dto) {
        restClient().post()
                .uri("/hit")
                .contentType(MediaType.APPLICATION_JSON)
                .body(dto)
                .retrieve()
                .toBodilessEntity();
    }

    public List<StatResponseDto> getStats(LocalDateTime start, LocalDateTime end,
                                          List<String> uris, boolean unique) {
        return restClient().get()
                .uri(uriBuilder -> uriBuilder
                        .path("/stats")
                        .queryParam("start", start.format(FORMATTER))
                        .queryParam("end", end.format(FORMATTER))
                        .queryParam("uris", uris)
                        .queryParam("unique", unique)
                        .build())
                .retrieve()
                .body(new ParameterizedTypeReference<List<StatResponseDto>>() {});
    }

    private RestClient restClient() {
        return RestClient.create(resolveBaseUrl());
    }

    private String resolveBaseUrl() {
        List<ServiceInstance> instances = discoveryClient.getInstances(statsServerId);
        if (instances.isEmpty()) {
            throw new StatsServerUnavailableException(
                    "Не найдено ни одного экземпляра сервиса статистики: " + statsServerId);
        }
        return instances.get(0).getUri().toString();
    }
}
