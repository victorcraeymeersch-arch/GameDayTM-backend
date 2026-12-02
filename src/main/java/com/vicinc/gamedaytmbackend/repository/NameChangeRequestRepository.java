package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.NameChangeRequest;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NameChangeRequestRepository extends JpaRepository<NameChangeRequest, UUID> {

    @Query("""
            select n from NameChangeRequest n
            join fetch n.user u
            order by case when n.status = 'PENDING' then 0 else 1 end asc, n.createdAt desc
            """)
    List<NameChangeRequest> findAllWithUserOrdered();

    @Query("""
            select n from NameChangeRequest n
            join fetch n.user u
            where upper(n.status) = upper(:status)
            order by n.createdAt desc
            """)
    List<NameChangeRequest> findByStatusWithUser(@Param("status") String status);

    @Query("""
            select n from NameChangeRequest n
            join fetch n.user u
            where u.id = :userId and n.status = 'PENDING'
            order by n.createdAt desc
            """)
    List<NameChangeRequest> findPendingByUserId(@Param("userId") UUID userId);

    @Query("""
            select n from NameChangeRequest n
            join fetch n.user u
            where n.id = :id
            """)
    Optional<NameChangeRequest> findByIdWithUser(@Param("id") UUID id);

    @Modifying
    @Query("delete from NameChangeRequest n where n.user.id = :userId")
    void deleteByUserId(@Param("userId") UUID userId);
}
