package co.joyeriapos.aplicacion.inventario;

import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.dominio.inventario.Pieza;

import java.util.List;

public class ListarPiezas {

    private final PiezaRepositorio piezas;

    public ListarPiezas(PiezaRepositorio piezas) {
        this.piezas = piezas;
    }

    public List<Pieza> ejecutar() {
        return piezas.todas();
    }
}
