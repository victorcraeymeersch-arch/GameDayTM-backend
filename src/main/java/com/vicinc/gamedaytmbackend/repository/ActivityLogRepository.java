package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.ActivityLog;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, UUID> {

    List<ActivityLog> findTop30ByOrderByCreatedAtDesc();
}
