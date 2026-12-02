package co.joyeriapos.aplicacion.oro;

import co.joyeriapos.aplicacion.seguridad.Auditor;
import co.joyeriapos.dominio.oro.Configuracion;
import co.joyeriapos.dominio.seguridad.Alcance;
import co.joyeriapos.dominio.seguridad.Permiso;

import java.time.Clock;

/** Configuración de la empresa. Si nunca se ha guardado, se usan los valores por defecto. */
public class ServicioConfiguracion {

    private final PuertosOro.ConfiguracionRepositorio repositorio;
    private final Auditor auditor;
    private final Clock reloj;

    public ServicioConfiguracion(PuertosOro.ConfiguracionRepositorio repositorio, Auditor auditor, Clock reloj) {
        this.repositorio = repositorio;
        this.auditor = auditor;
        this.reloj = reloj;
    }

    public Configuracion obtener() {
        return repositorio.obtener().orElseGet(() -> Configuracion.porDefecto(reloj.instant()));
    }

    public Configuracion actualizar(Alcance quien, Configuracion nueva) {
        quien.exigir(Permiso.ADMINISTRAR_SISTEMA);
        Configuracion anterior = obtener();
        Configuracion guardada = new Configuracion(nueva.redondeoTarifa(), nueva.redondeoTotal(), nueva.margenCompra(),
                nueva.antiguedadMaxima(), nueva.ajusteMaximo(), nueva.mermaToleradaFundicion(), nueva.empresa(),
                reloj.instant());
        repositorio.guardar(guardada);
        auditor.registrar(quien, null, "ACTUALIZAR_CONFIGURACION", "configuracion", null,
                "Antes: " + resumen(anterior) + " | Ahora: " + resumen(guardada));
        return guardada;
    }

    /** En la caja: guarda la configuración que llegó de la nube. */
    public void aplicarDesdeNube(Configuracion deLaNube) {
        repositorio.guardar(deLaNube);
    }

    private static String resumen(Configuracion c) {
        return "redondeo tarifa " + c.redondeoTarifa().modo() + " " + c.redondeoTarifa().multiplo().valor()
                + ", redondeo total " + c.redondeoTotal().modo() + " " + c.redondeoTotal().multiplo().valor()
                + ", margen " + c.margenCompra() + "%, antigüedad " + c.antiguedadMaxima()
                + ", ajuste " + c.ajusteMaximo() + "%, merma " + c.mermaToleradaFundicion() + "%";
    }
}
