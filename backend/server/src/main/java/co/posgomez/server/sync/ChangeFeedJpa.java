package co.posgomez.server.sync;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChangeFeedJpa extends JpaRepository<ChangeFeedEntity, Long> {

    @Query("""
            select c from ChangeFeedEntity c
            where c.seq > :cursor
              and (c.branchId = :branchId or c.branchId is null)
              and (c.originStationId is null or c.originStationId <> :exclude)
            order by c.seq
            """)
    List<ChangeFeedEntity> after(@Param("branchId") String branchId, @Param("cursor") long cursor,
                                 @Param("exclude") String exclude, Pageable page);
}
