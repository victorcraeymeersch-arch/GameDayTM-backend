package com.vicinc.gamedaytmbackend.repository;

import com.vicinc.gamedaytmbackend.domain.Role;
import com.vicinc.gamedaytmbackend.domain.UserAccount;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByUsernameIgnoreCase(String username);

    Optional<UserAccount> findByActivationToken(String activationToken);

    Optional<UserAccount> findByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    long countByRole(Role role);

    @Query("select coalesce(max(u.playerNumber), 0) from UserAccount u where u.role = :role")
    Integer findMaxPlayerNumberByRole(@Param("role") Role role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.id = :id")
    Optional<UserAccount> findByIdForUpdate(@Param("id") UUID id);

    @Query("select u from UserAccount u where u.role = :role and u.isActive = true and (u.pendingActivation is null or u.pendingActivation = false) order by coalesce(u.score, 0) desc, lower(u.displayName) asc, u.createdAt asc")
    List<UserAccount> findLeaderboard(@Param("role") Role role);

    @Query("select u from UserAccount u where u.role = :role order by coalesce(u.playerNumber, 2147483647) asc, lower(u.displayName) asc")
    List<UserAccount> findAllPlayersByNumber(@Param("role") Role role);

    @Query("select u from UserAccount u order by u.role desc, coalesce(u.score, 0) desc, lower(u.displayName) asc")
    List<UserAccount> findAllOrderedForHost();
}
