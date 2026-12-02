package co.posgomez.persistence.purchase;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PurchaseJpa extends JpaRepository<PurchaseEntity, String> {

    Optional<PurchaseEntity> findByIdempotencyKey(String key);

    List<PurchaseEntity> findAllByOrderByCreatedAtMsDesc(Pageable page);

    List<PurchaseEntity> findByBranchIdOrderByCreatedAtMsDesc(String branchId, Pageable page);

    List<PurchaseEntity> findByCreatedAtMsGreaterThanEqualAndCreatedAtMsLessThan(long from, long to);

    /** Numbers are zero padded, so the highest text is the highest number. */
    @Query("select max(p.number) from PurchaseEntity p where p.number like concat(:prefix, '-%')")
    String highestNumber(@Param("prefix") String prefix);

    List<PurchaseEntity> findByBranchIdAndCreatedAtMsGreaterThanEqualAndCreatedAtMsLessThan(String branchId, long from,
                                                                                           long to);
}
