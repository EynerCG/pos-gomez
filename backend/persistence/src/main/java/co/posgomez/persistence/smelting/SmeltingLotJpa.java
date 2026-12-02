package co.posgomez.persistence.smelting;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SmeltingLotJpa extends JpaRepository<SmeltingLotEntity, String> {

    List<SmeltingLotEntity> findAllByOrderByCreatedAtMsDesc(Pageable page);

    List<SmeltingLotEntity> findByBranchIdOrderByCreatedAtMsDesc(String branchId, Pageable page);

    /** Numbers are zero padded, so the highest text is the highest number. */
    @Query("select max(l.number) from SmeltingLotEntity l where l.number like concat(:series, '%')")
    String highestNumber(@Param("series") String series);
}
