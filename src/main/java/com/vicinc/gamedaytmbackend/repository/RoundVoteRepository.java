package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.RoundVote;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoundVoteRepository extends JpaRepository<RoundVote, UUID> {

    @Query("""
            select v from RoundVote v
            join fetch v.round round
            join fetch v.voter voter
            left join fetch v.targetUser target
            where round.id = :roundId
            order by v.createdAt asc
            """)
    List<RoundVote> findAllByRoundIdWithUsers(@Param("roundId") UUID roundId);

    @Query("""
            select v from RoundVote v
            join fetch v.round round
            join fetch v.voter voter
            left join fetch v.targetUser target
            where round.id = :roundId and voter.id = :voterId
            """)
    Optional<RoundVote> findByRoundIdAndVoterId(@Param("roundId") UUID roundId, @Param("voterId") UUID voterId);

    boolean existsByRoundIdAndVoterId(UUID roundId, UUID voterId);

    @Modifying
    @Query("delete from RoundVote v where v.voter.id = :userId or v.targetUser.id = :userId")
    void deleteByVoterOrTargetUserId(@Param("userId") UUID userId);

    @Modifying
    @Query("delete from RoundVote v where v.round.id = :roundId")
    void deleteByRoundId(@Param("roundId") UUID roundId);
}
