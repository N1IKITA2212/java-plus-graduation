package ru.practicum.user.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import ru.practicum.user.dto.UserShortDto;
import ru.practicum.user.service.UserService;

import java.util.List;

/**
 * Not exposed through the Gateway - reachable only service-to-service via Eureka/Feign.
 */
@RestController
@RequestMapping("/internal/users")
@RequiredArgsConstructor
public class InternalUserController {

    private final UserService userService;

    @GetMapping
    public List<UserShortDto> getUsers(@RequestParam("ids") List<Long> ids) {
        return userService.getUsersByIds(ids);
    }

    @GetMapping("/{id}/exists")
    public boolean existsUser(@PathVariable("id") Long id) {
        return userService.existsUser(id);
    }
}
