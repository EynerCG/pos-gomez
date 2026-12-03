package co.posgomez.persistence.purchase;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PurchaseJpa extends JpaRepository<PurchaseEntity, String> {

    Optional<PurchaseEntity> findByIdempotencyKey(String key);

    List<PurchaseEntity> findBySellerId(String sellerId);

    List<PurchaseEntity> findAllByOrderByCreatedAtMsDesc(Pageable page);

    List<PurchaseEntity> findByBranchIdOrderByCreatedAtMsDesc(String branchId, Pageable page);

    List<PurchaseEntity> findByCreatedAtMsGreaterThanEqualAndCreatedAtMsLessThan(long from, long to);

    /**
     * Numbers are zero padded, so the highest text is the highest number. The length keeps the series apart:
     * "C1-000123" (continuous) and "C1-2027-000001" (yearly) both start with "C1-".
     */
    @Query("select max(p.number) from PurchaseEntity p where p.number like concat(:series, '-%')"
            + " and length(p.number) = :length")
    String highestNumber(@Param("series") String series, @Param("length") int length);

    List<PurchaseEntity> findByBranchIdAndCreatedAtMsGreaterThanEqualAndCreatedAtMsLessThan(String branchId, long from,
                                                                                           long to);
}
