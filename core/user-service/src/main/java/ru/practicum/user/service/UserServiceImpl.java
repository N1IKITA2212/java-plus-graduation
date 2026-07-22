package ru.practicum.user.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.common.exception.ConflictException;
import ru.practicum.common.util.PaginationUtil;
import ru.practicum.user.dto.NewUserRequest;
import ru.practicum.user.dto.UserDto;
import ru.practicum.user.dto.UserShortDto;
import ru.practicum.user.mapper.UserMapper;
import ru.practicum.user.model.User;
import ru.practicum.user.repository.SubscriptionRepository;
import ru.practicum.user.repository.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final UserRepository userRepository;
    private final SubscriptionRepository subscriptionRepository;

    @Override
    @Transactional
    public UserDto createUser(NewUserRequest newUserRequest) {
        validateEmailExists(newUserRequest.getEmail());
        User userToCreate = userMapper.mapToUser(newUserRequest);
        User createdUser = userRepository.save(userToCreate);
        return userMapper.mapToResponseDto(createdUser);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserDto> getUsers(List<Long> ids, Integer from, Integer size) {
        List<User> existingUsers = (ids == null || ids.isEmpty())
                ? userRepository.findAllWithOffset(from, size)
                : userRepository.findByIdsWithOffset(ids, from, size);

        return userMapper.mapToListResponseDto(existingUsers);
    }

    @Override
    @Transactional
    public void deleteUser(Long userId) {
        userRepository.deleteById(userId);
    }

    @Override
    public List<UserShortDto> getUserFollowers(Long userId, int from, int size) {
        Pageable pageable = PaginationUtil.createPageRequest(from, size);
        List<User> followers = subscriptionRepository.findFollowers(userId, pageable);
        return userMapper.mapToListUserShortDto(followers);
    }

    @Override
    public List<UserShortDto> getUserFollowing(Long userId, int from, int size) {
        Pageable pageable = PaginationUtil.createPageRequest(from, size);
        List<User> followings = subscriptionRepository.findFollowings(userId, pageable);
        return userMapper.mapToListUserShortDto(followings);
    }

    @Override
    public List<UserShortDto> getUsersByIds(List<Long> ids) {
        return userMapper.mapToListUserShortDto(userRepository.findAllByIdIn(ids));
    }

    @Override
    public boolean existsUser(Long userId) {
        return userRepository.existsById(userId);
    }

    private void validateEmailExists(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("User with email=" + email + " already exists");
        }
    }
}
