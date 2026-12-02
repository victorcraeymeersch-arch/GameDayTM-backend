package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.RoundScore;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoundScoreRepository extends JpaRepository<RoundScore, UUID> {

    @Query("""
            select rs from RoundScore rs
            join fetch rs.user u
            join fetch rs.round r
            where r.id = :roundId
            order by rs.points desc, coalesce(rs.suggestedPoints, -2147483648) desc, rs.updatedAt asc
            """)
    List<RoundScore> findAllByRoundIdWithUser(@Param("roundId") UUID roundId);

    @Query("""
            select rs from RoundScore rs
            join fetch rs.user u
            join fetch rs.round r
            where r.id = :roundId and u.id = :userId
            """)
    Optional<RoundScore> findByRoundIdAndUserIdWithUser(@Param("roundId") UUID roundId, @Param("userId") UUID userId);

    @Query("""
            select rs from RoundScore rs
            join fetch rs.user u
            join fetch rs.round r
            where u.id = :userId
            order by coalesce(r.finishedAt, r.startedAt, r.createdAt) asc, rs.updatedAt asc
            """)
    List<RoundScore> findAllByUserIdWithRound(@Param("userId") UUID userId);

    @Query("""
            select rs from RoundScore rs
            join fetch rs.user u
            join fetch rs.round r
            where r.id in :roundIds
            order by rs.points desc, coalesce(rs.suggestedPoints, -2147483648) desc, rs.updatedAt asc
            """)
    List<RoundScore> findAllByRoundIdsWithUser(@Param("roundIds") List<UUID> roundIds);

    @Query("select rs.user.id, count(distinct rs.round.id) from RoundScore rs where upper(rs.round.status) in ('ACTIVE', 'FINISHED') group by rs.user.id")
    List<Object[]> countPlayedRoundsPerUser();

    @Modifying
    @Query("delete from RoundScore rs where rs.user.id = :userId")
    void deleteByUserId(@Param("userId") UUID userId);

    @Modifying
    @Query("delete from RoundScore rs where rs.round.id = :roundId")
    void deleteByRoundId(@Param("roundId") UUID roundId);
}
