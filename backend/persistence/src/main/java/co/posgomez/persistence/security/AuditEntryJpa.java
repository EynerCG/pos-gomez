package co.posgomez.persistence.security;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEntryJpa extends JpaRepository<AuditEntryEntity, String> {

    List<AuditEntryEntity> findAllByOrderByOccurredAtMsDesc(Pageable page);
}
