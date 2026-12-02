package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.GameTemplate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameTemplateRepository extends JpaRepository<GameTemplate, UUID> {

    List<GameTemplate> findAllByOrderByTitleAsc();

    boolean existsByTitleIgnoreCase(String title);
}
