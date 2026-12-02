package co.joyeriapos.dominio.seguridad;

import co.joyeriapos.dominio.comun.Ids;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SeguridadDominioTest {

    private static final Instant AHORA = Instant.parse("2026-12-01T15:00:00Z");
    private final UUID sedeA = Ids.nuevo();
    private final UUID sedeB = Ids.nuevo();

    @Test
    void elDuenoTieneTodosLosPermisosYElAdministradorNoFijaTarifasNiAdministra() {
        for (Permiso p : Permiso.values()) {
            assertThat(MatrizPermisos.permite(Rol.DUENO, p)).as(p.name()).isTrue();
        }
        assertThat(MatrizPermisos.permite(Rol.ADMINISTRADOR, Permiso.OPERAR)).isTrue();
        assertThat(MatrizPermisos.permite(Rol.ADMINISTRADOR, Permiso.FUNDIR_Y_VENDER_LOTES)).isTrue();
        assertThat(MatrizPermisos.permite(Rol.ADMINISTRADOR, Permiso.FIJAR_TARIFAS)).isFalse();
        assertThat(MatrizPermisos.permite(Rol.ADMINISTRADOR, Permiso.AUTORIZAR_EXCEPCIONES)).isFalse();
        assertThat(MatrizPermisos.permite(Rol.ADMINISTRADOR, Permiso.ADMINISTRAR_SISTEMA)).isFalse();
        assertThat(MatrizPermisos.permite(Rol.ADMINISTRADOR, Permiso.DECIDIR_ALERTAS)).isFalse();
        assertThat(MatrizPermisos.permite(Rol.ADMINISTRADOR, Permiso.VER_AUDITORIA)).isFalse();
    }

    @Test
    void elAdministradorSoloVeSuSedeYElDuenoTodas() {
        Alcance admin = new Alcance(Ids.nuevo(), Rol.ADMINISTRADOR, Optional.of(sedeA));
        Alcance dueno = new Alcance(Ids.nuevo(), Rol.DUENO, Optional.empty());

        assertThat(admin.incluye(sedeA)).isTrue();
        assertThat(admin.incluye(sedeB)).isFalse();
        assertThat(dueno.incluye(sedeB)).isTrue();
        assertThatThrownBy(() -> admin.exigir(Permiso.OPERAR, sedeB)).isInstanceOf(FueraDeAlcanceException.class);
        assertThatThrownBy(() -> admin.exigir(Permiso.FIJAR_TARIFAS)).isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void reglasDeRolYSede() {
        assertThatThrownBy(() -> Usuario.nuevo("ana", "Ana", "h", Rol.ADMINISTRADOR, null, AHORA))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> Usuario.nuevo("eyner", "Eyner", "h", Rol.DUENO, sedeA, AHORA))
                .isInstanceOf(ReglaNegocioException.class);
        assertThatThrownBy(() -> Usuario.nuevo("a b", "X", "h", Rol.DUENO, null, AHORA))
                .isInstanceOf(ReglaNegocioException.class);
        assertThat(Usuario.nuevo("  Ana.Gomez ", "Ana", "h", Rol.ADMINISTRADOR, sedeA, AHORA).usuario())
                .isEqualTo("ana.gomez");
    }

    @Test
    void cincoIntentosFallidosBloqueanQuinceMinutos() {
        Usuario u = Usuario.nuevo("ana", "Ana", "h", Rol.ADMINISTRADOR, sedeA, AHORA);
        for (int i = 0; i < Usuario.MAXIMO_INTENTOS - 1; i++) {
            u = u.conIntentoFallido(AHORA);
            assertThat(u.bloqueado(AHORA)).isFalse();
        }
        u = u.conIntentoFallido(AHORA);
        assertThat(u.bloqueado(AHORA)).isTrue();
        assertThat(u.bloqueado(AHORA.plus(Usuario.BLOQUEO))).isFalse();
        assertThat(u.conIngresoExitoso(AHORA).intentosFallidos()).isZero();
    }

    @Test
    void prefijoDeCajaValido() {
        assertThat(Dispositivo.nuevo("Caja 1", sedeA, "C01", "hash", AHORA).revocado()).isFalse();
        assertThatThrownBy(() -> Dispositivo.nuevo("Caja 1", sedeA, "c-1", "hash", AHORA))
                .isInstanceOf(ReglaNegocioException.class);
    }
}
