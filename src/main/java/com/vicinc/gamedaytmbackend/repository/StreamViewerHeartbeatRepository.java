package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.StreamViewerHeartbeat;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StreamViewerHeartbeatRepository extends JpaRepository<StreamViewerHeartbeat, UUID> {

    Optional<StreamViewerHeartbeat> findByViewerSessionId(String viewerSessionId);

    long countByLastSeenAtAfter(Instant cutoff);

    @Modifying
    @Query("delete from StreamViewerHeartbeat s where s.lastSeenAt < :cutoff")
    void deleteStaleBefore(@Param("cutoff") Instant cutoff);
}
