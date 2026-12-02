package co.posgomez.persistence.security;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SessionJpa extends JpaRepository<SessionEntity, String> {

    Optional<SessionEntity> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update SessionEntity s set s.revoked = true where s.userId = :userId")
    void revokeAll(@Param("userId") String userId);
}
