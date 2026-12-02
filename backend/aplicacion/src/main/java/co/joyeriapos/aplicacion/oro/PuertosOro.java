package co.joyeriapos.aplicacion.oro;

import co.joyeriapos.dominio.oro.Configuracion;
import co.joyeriapos.dominio.oro.CotizacionReferencia;
import co.joyeriapos.dominio.oro.Ley;
import co.joyeriapos.dominio.oro.TarifaCompra;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puertos de salida de tarifas del oro y configuración. */
public final class PuertosOro {

    private PuertosOro() {
    }

    public interface LeyRepositorio {
        void guardar(Ley ley);

        Optional<Ley> porId(UUID id);

        Optional<Ley> porCodigo(String codigo);

        /** Ordenadas por {@link Ley#orden()}. */
        List<Ley> todas();
    }

    public interface CotizacionRepositorio {
        void guardar(CotizacionReferencia cotizacion);

        Optional<CotizacionReferencia> porId(UUID id);

        Optional<CotizacionReferencia> ultima();
    }

    public interface TarifaCompraRepositorio {
        void guardar(TarifaCompra tarifa);

        Optional<TarifaCompra> vigente(UUID leyId);

        /** La más reciente primero. */
        List<TarifaCompra> historial(UUID leyId, int limite);

        boolean existe(UUID id);
    }

    public interface ConfiguracionRepositorio {
        /** Vacía solo antes de la primera vez que se guarda. */
        Optional<Configuracion> obtener();

        void guardar(Configuracion configuracion);
    }
}
