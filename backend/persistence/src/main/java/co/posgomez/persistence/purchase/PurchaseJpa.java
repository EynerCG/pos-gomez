package co.posgomez.persistence.purchase;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PurchaseJpa extends JpaRepository<PurchaseEntity, String> {

    Optional<PurchaseEntity> findByIdempotencyKey(String key);

    List<PurchaseEntity> findAllByOrderByCreatedAtMsDesc(Pageable page);

    List<PurchaseEntity> findByBranchIdOrderByCreatedAtMsDesc(String branchId, Pageable page);

    List<PurchaseEntity> findByCreatedAtMsGreaterThanEqualAndCreatedAtMsLessThan(long from, long to);

    List<PurchaseEntity> findByBranchIdAndCreatedAtMsGreaterThanEqualAndCreatedAtMsLessThan(String branchId, long from,
                                                                                           long to);
}
