package co.posgomez.persistence.gold;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuoteJpa extends JpaRepository<QuoteEntity, String> {

    Optional<QuoteEntity> findFirstByOrderByQuotedAtMsDesc();

    List<QuoteEntity> findByQuotedAtMsGreaterThanEqualAndQuotedAtMsLessThanOrderByQuotedAtMsAsc(long from, long to);
}
