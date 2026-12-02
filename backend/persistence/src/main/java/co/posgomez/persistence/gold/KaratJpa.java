package co.posgomez.persistence.gold;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface KaratJpa extends JpaRepository<KaratEntity, String> {

    Optional<KaratEntity> findByCode(String code);

    List<KaratEntity> findAllByOrderBySortOrderAscCodeAsc();
}
