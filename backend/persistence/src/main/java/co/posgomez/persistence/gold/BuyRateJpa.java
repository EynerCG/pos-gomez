package co.posgomez.persistence.gold;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BuyRateJpa extends JpaRepository<BuyRateEntity, String> {

    Optional<BuyRateEntity> findFirstByKaratIdOrderByEffectiveFromMsDescIdDesc(String karatId);

    List<BuyRateEntity> findByKaratIdOrderByEffectiveFromMsDescIdDesc(String karatId, Pageable page);
}
