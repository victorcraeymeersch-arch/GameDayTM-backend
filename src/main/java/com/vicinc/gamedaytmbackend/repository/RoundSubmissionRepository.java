package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.RoundSubmission;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoundSubmissionRepository extends JpaRepository<RoundSubmission, UUID> {

    @Query("select s from RoundSubmission s join fetch s.user join fetch s.round where s.round.id = :roundId order by s.createdAt asc")
    List<RoundSubmission> findAllByRoundIdWithUser(@Param("roundId") UUID roundId);

    @Query("select s from RoundSubmission s join fetch s.user join fetch s.round where s.round.id = :roundId and s.user.id = :userId order by s.createdAt desc")
    List<RoundSubmission> findByRoundIdAndUserIdOrderByCreatedAtDesc(@Param("roundId") UUID roundId, @Param("userId") UUID userId);

    @Query("select s from RoundSubmission s join fetch s.user join fetch s.round where s.id = :id")
    Optional<RoundSubmission> findByIdWithUserAndRound(@Param("id") UUID id);

    @Modifying
    @Query("delete from RoundSubmission s where s.user.id = :userId")
    void deleteByUserId(@Param("userId") UUID userId);

    @Modifying
    @Query("delete from RoundSubmission s where s.round.id = :roundId")
    void deleteByRoundId(@Param("roundId") UUID roundId);
}
