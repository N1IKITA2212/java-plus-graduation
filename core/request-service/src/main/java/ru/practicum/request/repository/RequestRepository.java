package ru.practicum.request.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.practicum.request.model.Request;
import ru.practicum.request.model.RequestStatus;

import java.util.List;

public interface RequestRepository extends JpaRepository<Request, Long> {

    boolean existsByRequesterIdAndEventId(Long userId, Long eventId);

    long countByEventIdAndStatus(Long eventId, RequestStatus requestStatus);

    List<Request> findAllByRequesterId(Long userId);

    List<Request> findAllByEventIdAndStatus(Long eventId, RequestStatus requestStatus);

    List<Request> findAllByEventId(Long eventId);

    @Query("SELECT r.eventId FROM Request r WHERE r.eventId IN :eventIds AND r.status = :status")
    List<Long> findEventIdsByEventIdInAndStatus(@Param("eventIds") List<Long> eventIds,
                                                @Param("status") RequestStatus status);
}
