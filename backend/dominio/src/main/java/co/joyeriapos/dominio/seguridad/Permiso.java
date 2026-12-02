package co.joyeriapos.dominio.seguridad;

/** Acciones que la matriz de permisos autoriza o niega por rol. */
public enum Permiso {
    /** Comprar oro, retroventas (intereses, prórroga, rescate), abrir y cerrar caja. */
    OPERAR,
    /** Ajustar el precio de una compra dentro del rango permitido. */
    AJUSTAR_PRECIO_EN_RANGO,
    /** Ajustar fuera del rango, anular compras o contratos. */
    AUTORIZAR_EXCEPCIONES,
    /** Armar lotes de fundición y venderlos a la fundidora o C.I. */
    FUNDIR_Y_VENDER_LOTES,
    FIJAR_TARIFAS,
    /** Configuración, sedes, usuarios y dispositivos. */
    ADMINISTRAR_SISTEMA,
    /** Decidir alertas UIAF como oficial de cumplimiento. */
    DECIDIR_ALERTAS,
    VER_REPORTES,
    VER_AUDITORIA
}
