package co.posgomez.persistence.purchase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LedgerMovementJpa extends JpaRepository<LedgerMovementEntity, String> {

    /** Rows of [branchId, karatId, grams in mg, fine grams in mg], inflows minus outflows. */
    @Query("""
            select m.branchId, m.karatId,
                   sum(case when m.direction = 'IN' then m.grossMg else -m.grossMg end),
                   sum(case when m.direction = 'IN' then m.fineMg else -m.fineMg end)
            from LedgerMovementEntity m
            where (:branchId is null or m.branchId = :branchId)
            group by m.branchId, m.karatId
            """)
    List<Object[]> balances(@Param("branchId") String branchId);
}
