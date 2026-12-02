package co.posgomez.persistence.purchase;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShiftJpa extends JpaRepository<ShiftEntity, String> {

    Optional<ShiftEntity> findFirstByBranchIdAndStationIdAndStatus(String branchId, String stationId, String status);

    Optional<ShiftEntity> findFirstByBranchIdAndStationIdIsNullAndStatus(String branchId, String status);

    List<ShiftEntity> findByStatus(String status);

    List<ShiftEntity> findAllByOrderByOpenedAtMsDesc(Pageable page);

    List<ShiftEntity> findByBranchIdOrderByOpenedAtMsDesc(String branchId, Pageable page);

    List<ShiftEntity> findByBranchIdAndStatus(String branchId, String status);
}
