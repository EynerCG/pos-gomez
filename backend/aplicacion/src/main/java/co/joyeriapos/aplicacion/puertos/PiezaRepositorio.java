package co.joyeriapos.aplicacion.puertos;

import co.joyeriapos.dominio.inventario.Pieza;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: dónde se guardan las piezas (PostgreSQL en la nube, SQLite en la caja). */
public interface PiezaRepositorio {

    Optional<Pieza> porId(UUID id);

    Optional<Pieza> porCodigo(String codigoBarras);

    List<Pieza> todas();

    void guardar(Pieza pieza);
}
