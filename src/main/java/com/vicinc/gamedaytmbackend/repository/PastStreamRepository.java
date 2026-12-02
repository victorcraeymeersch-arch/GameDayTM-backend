package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.PastStream;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PastStreamRepository extends JpaRepository<PastStream, UUID> {

    List<PastStream> findAllByOrderByIsLatestDescStreamedAtDescCreatedAtDesc();

    Optional<PastStream> findFirstByIsLatestTrueOrderByStreamedAtDesc();
}
