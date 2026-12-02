package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.StreamSettings;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StreamSettingsRepository extends JpaRepository<StreamSettings, UUID> {

    Optional<StreamSettings> findByConfigKey(String configKey);
}
