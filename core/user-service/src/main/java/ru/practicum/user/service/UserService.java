package ru.practicum.user.service;

import ru.practicum.user.dto.NewUserRequest;
import ru.practicum.user.dto.UserDto;
import ru.practicum.user.dto.UserShortDto;

import java.util.List;

public interface UserService {

    UserDto createUser(NewUserRequest newUserRequest);

    List<UserDto> getUsers(List<Long> ids, Integer from, Integer size);

    void deleteUser(Long userId);

    List<UserShortDto> getUserFollowers(Long userId, int from, int size);

    List<UserShortDto> getUserFollowing(Long userId, int from, int size);

    List<UserShortDto> getUsersByIds(List<Long> ids);

    boolean existsUser(Long userId);
}
