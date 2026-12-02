package co.posgomez.persistence.smelting;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SmeltingLotJpa extends JpaRepository<SmeltingLotEntity, String> {

    List<SmeltingLotEntity> findAllByOrderByCreatedAtMsDesc(Pageable page);

    List<SmeltingLotEntity> findByBranchIdOrderByCreatedAtMsDesc(String branchId, Pageable page);
}
