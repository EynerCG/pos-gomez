package co.posgomez.persistence.purchase;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ReceiptSequenceJpa extends JpaRepository<ReceiptSequenceEntity, String> {

    /** Locks the row so two purchases never get the same number (PostgreSQL; SQLite has a single writer). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ReceiptSequenceEntity s where s.prefix = :prefix")
    Optional<ReceiptSequenceEntity> lockByPrefix(@Param("prefix") String prefix);
}
