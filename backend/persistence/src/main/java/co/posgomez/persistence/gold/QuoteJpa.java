package co.posgomez.persistence.gold;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface QuoteJpa extends JpaRepository<QuoteEntity, String> {

    Optional<QuoteEntity> findFirstByOrderByQuotedAtMsDesc();
}
