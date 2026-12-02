package co.joyeriapos.aplicacion.inventario;

import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.dominio.comun.Dinero;
import co.joyeriapos.dominio.comun.Gramos;
import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.Pureza;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import co.joyeriapos.dominio.inventario.Pieza;

public class RegistrarPieza {

    private final PiezaRepositorio piezas;

    public RegistrarPieza(PiezaRepositorio piezas) {
        this.piezas = piezas;
    }

    public Pieza ejecutar(NuevaPieza datos) {
        if (datos.codigoBarras() != null && piezas.porCodigo(datos.codigoBarras().trim()).isPresent()) {
            throw new ReglaNegocioException("Ya existe una pieza con el código " + datos.codigoBarras());
        }
        Pieza pieza = Pieza.nueva(Ids.nuevo(), datos.codigoBarras(), datos.descripcion(), datos.metal(),
                new Pureza(datos.purezaMilesimas()), new Gramos(datos.pesoGramos()), Dinero.cop(datos.manoObra()));
        piezas.guardar(pieza);
        return pieza;
    }
}
