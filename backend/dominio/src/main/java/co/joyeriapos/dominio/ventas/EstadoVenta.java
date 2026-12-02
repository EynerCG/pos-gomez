package co.joyeriapos.dominio.ventas;

public enum EstadoVenta {
    /** Venta válida. */
    CONFIRMADA,
    /** La pieza ya se había vendido en otra caja: requiere revisión. */
    CONFLICTO
}
