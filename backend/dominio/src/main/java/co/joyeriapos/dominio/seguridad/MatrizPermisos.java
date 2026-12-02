package co.joyeriapos.dominio.seguridad;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Qué puede hacer cada rol. El alcance (todas las sedes o una) lo decide {@link Alcance};
 * esta matriz solo dice si la acción está permitida.
 */
public final class MatrizPermisos {

    private static final Map<Rol, Set<Permiso>> PERMISOS = Map.of(
            Rol.DUENO, EnumSet.allOf(Permiso.class),
            Rol.ADMINISTRADOR, EnumSet.of(
                    Permiso.OPERAR,
                    Permiso.AJUSTAR_PRECIO_EN_RANGO,
                    Permiso.FUNDIR_Y_VENDER_LOTES,
                    Permiso.VER_REPORTES));

    private MatrizPermisos() {
    }

    public static boolean permite(Rol rol, Permiso permiso) {
        return PERMISOS.get(rol).contains(permiso);
    }
}
