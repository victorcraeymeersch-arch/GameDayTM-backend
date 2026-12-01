package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.GameRound;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameRoundRepository extends JpaRepository<GameRound, UUID> {

    List<GameRound> findAllByOrderBySortOrderAscCreatedAtAsc();

    List<GameRound> findByStatusOrderBySortOrderAscCreatedAtAsc(String status);

    boolean existsByTitleIgnoreCase(String title);

    boolean existsByStatus(String status);
}
