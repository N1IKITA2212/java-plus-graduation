package ru.practicum.user.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import ru.practicum.user.dto.UserShortDto;

import java.util.List;

@FeignClient(name = "user-service", path = "/internal/users", fallback = UserClientFallback.class)
public interface UserClient {

    @GetMapping
    List<UserShortDto> getUsers(@RequestParam("ids") List<Long> ids);

    @GetMapping("/{id}/exists")
    boolean existsUser(@PathVariable("id") Long id);
}
