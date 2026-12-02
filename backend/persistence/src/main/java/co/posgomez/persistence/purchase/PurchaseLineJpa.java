package co.posgomez.persistence.purchase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PurchaseLineJpa extends JpaRepository<PurchaseLineEntity, String> {

    List<PurchaseLineEntity> findByPurchaseIdOrderByPositionAsc(String purchaseId);

    boolean existsByPurchaseIdAndLotIdIsNotNull(String purchaseId);

    /** Rows of [line, purchase] for confirmed purchases of the branch whose lines are not in a lot. */
    @Query("""
            select l, p from PurchaseLineEntity l, PurchaseEntity p
            where l.purchaseId = p.id and p.branchId = :branchId and p.status = 'CONFIRMED' and l.lotId is null
            order by p.createdAtMs, l.position
            """)
    List<Object[]> inVault(@Param("branchId") String branchId);

    @Modifying
    @Query("update PurchaseLineEntity l set l.lotId = :lotId where l.id in :ids")
    void assignToLot(@Param("ids") Collection<String> ids, @Param("lotId") String lotId);

    @Modifying
    @Query("update PurchaseLineEntity l set l.lotId = null where l.id in :ids and l.lotId = :lotId")
    void releaseFromLot(@Param("ids") Collection<String> ids, @Param("lotId") String lotId);
}
