package co.joyeriapos.aplicacion.ventas;

import co.joyeriapos.aplicacion.puertos.VentaRepositorio;
import co.joyeriapos.dominio.ventas.Venta;

import java.util.List;

public class ListarVentasRecientes {

    private final VentaRepositorio ventas;

    public ListarVentasRecientes(VentaRepositorio ventas) {
        this.ventas = ventas;
    }

    public List<Venta> ejecutar() {
        return ventas.recientes(50);
    }
}
