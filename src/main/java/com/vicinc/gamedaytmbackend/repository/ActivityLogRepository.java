package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, UUID> {

    List<ActivityLog> findTop30ByOrderByCreatedAtDesc();

    List<ActivityLog> findByOrderByCreatedAtDesc(Pageable pageable);

    List<ActivityLog> findTop12ByOrderByCreatedAtDesc();

    Optional<ActivityLog> findTop1ByUndoneFalseOrderByCreatedAtDesc();

    List<ActivityLog> findByTargetUserIdAndUndoneFalseOrderByCreatedAtAsc(UUID targetUserId);

    List<ActivityLog> findByTargetUserIdOrderByCreatedAtAsc(UUID targetUserId);
}
