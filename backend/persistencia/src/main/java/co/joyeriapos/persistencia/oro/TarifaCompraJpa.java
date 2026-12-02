package co.joyeriapos.persistencia.oro;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TarifaCompraJpa extends JpaRepository<TarifaCompraEntidad, String> {
    Optional<TarifaCompraEntidad> findFirstByLeyIdOrderByVigenteDesdeMsDescIdDesc(String leyId);

    List<TarifaCompraEntidad> findByLeyIdOrderByVigenteDesdeMsDescIdDesc(String leyId, Pageable pagina);
}
