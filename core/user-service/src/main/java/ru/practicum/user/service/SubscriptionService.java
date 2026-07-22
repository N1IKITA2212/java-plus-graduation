package ru.practicum.user.service;

public interface SubscriptionService {

    void follow(Long userId, Long targetUserId);

    void unfollow(Long userId, Long targetUserId);
}
