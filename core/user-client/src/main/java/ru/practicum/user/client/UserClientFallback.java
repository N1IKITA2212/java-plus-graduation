package ru.practicum.user.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.practicum.common.exception.ServiceUnavailableException;
import ru.practicum.user.dto.UserShortDto;

import java.util.List;

@Slf4j
@Component
public class UserClientFallback implements UserClient {

    @Override
    public List<UserShortDto> getUsers(List<Long> ids) {
        log.warn("user-service unavailable, returning placeholder users for ids={}", ids);
        return ids.stream()
                .map(id -> UserShortDto.builder().id(id).name("Unavailable").build())
                .toList();
    }

    @Override
    public boolean existsUser(Long id) {
        throw new ServiceUnavailableException("user-service is unavailable, cannot verify user id=" + id);
    }
}
