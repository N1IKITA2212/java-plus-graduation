package ru.practicum.feature.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.practicum.feature.model.Compilation;

import java.util.List;

@Repository
public interface CompilationRepository extends JpaRepository<Compilation, Long> {

    @Query("SELECT c.id FROM Compilation AS c WHERE (:pinned IS NULL OR c.pinned = :pinned)")
    List<Long> findIds(@Param("pinned") Boolean pinned, Pageable pageable);
}
