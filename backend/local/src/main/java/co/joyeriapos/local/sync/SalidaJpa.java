package co.joyeriapos.local.sync;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SalidaJpa extends JpaRepository<SalidaEntidad, String> {

    List<SalidaEntidad> findTop100ByEnviadoMsIsNullOrderByCreadoMsAsc();

    long countByEnviadoMsIsNull();
}
