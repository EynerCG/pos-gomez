package co.posgomez.local.station;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutboxJpa extends JpaRepository<OutboxEntity, String> {

    List<OutboxEntity> findTop500BySentAtMsIsNullOrderByCreatedAtMsAsc();

    long countBySentAtMsIsNull();

    /** Changes the cloud rejected (conflicts): they are not retried and need a person to review them. */
    long countBySentAtMsIsNotNullAndLastErrorIsNotNull();
}
