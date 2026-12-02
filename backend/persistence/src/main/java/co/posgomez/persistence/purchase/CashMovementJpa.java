package co.posgomez.persistence.purchase;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CashMovementJpa extends JpaRepository<CashMovementEntity, String> {

    List<CashMovementEntity> findByShiftIdOrderByCreatedAtMsAsc(String shiftId);
}
