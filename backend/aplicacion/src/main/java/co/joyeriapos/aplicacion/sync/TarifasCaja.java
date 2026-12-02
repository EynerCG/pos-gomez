package co.joyeriapos.aplicacion.sync;

import co.joyeriapos.aplicacion.oro.PuertosOro;
import co.joyeriapos.aplicacion.oro.ServicioConfiguracion;
import co.joyeriapos.dominio.oro.Configuracion;
import co.joyeriapos.dominio.oro.Ley;
import co.joyeriapos.dominio.oro.TarifaCompra;

import java.util.List;

/**
 * Lo que la caja baja de la nube para comprar sin conexión: leyes, tarifa vigente de cada una y la
 * configuración (redondeo, antigüedad máxima, ajuste permitido).
 */
public record TarifasCaja(List<Ley> leyes, List<TarifaCompra> tarifas, Configuracion configuracion) {

    /** En la caja: guarda lo recibido. Las tarifas son inmutables, así que solo se agregan las nuevas. */
    public static class Aplicar {

        private final PuertosOro.LeyRepositorio leyes;
        private final PuertosOro.TarifaCompraRepositorio tarifas;
        private final ServicioConfiguracion configuracion;

        public Aplicar(PuertosOro.LeyRepositorio leyes, PuertosOro.TarifaCompraRepositorio tarifas,
                       ServicioConfiguracion configuracion) {
            this.leyes = leyes;
            this.tarifas = tarifas;
            this.configuracion = configuracion;
        }

        public void ejecutar(TarifasCaja datos) {
            datos.leyes().forEach(leyes::guardar);
            datos.tarifas().stream().filter(t -> !tarifas.existe(t.id())).forEach(tarifas::guardar);
            configuracion.aplicarDesdeNube(datos.configuracion());
        }
    }
}
