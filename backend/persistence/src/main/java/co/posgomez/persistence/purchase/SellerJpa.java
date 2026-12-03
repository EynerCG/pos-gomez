package co.posgomez.persistence.purchase;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SellerJpa extends JpaRepository<SellerEntity, String> {

    Optional<SellerEntity> findFirstByDocumentTypeAndDocumentNumberOrderByCreatedAtMsAsc(String type, String number);

    @Query("""
            select s from SellerEntity s
            where s.mergedInto is null
              and (lower(s.name) like concat('%', :text, '%') or lower(s.documentNumber) like concat('%', :text, '%'))
            order by s.name
            """)
    List<SellerEntity> search(@Param("text") String text, Pageable page);
}
