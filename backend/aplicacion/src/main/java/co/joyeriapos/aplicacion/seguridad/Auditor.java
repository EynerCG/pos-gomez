package co.joyeriapos.aplicacion.seguridad;

import co.joyeriapos.dominio.seguridad.Alcance;
import co.joyeriapos.dominio.seguridad.Permiso;
import co.joyeriapos.dominio.seguridad.RegistroAuditoria;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** Registra y consulta la auditoría. Lo usan todos los casos de uso que cambian datos. */
public class Auditor {

    private final Puertos.AuditoriaRepositorio repositorio;
    private final Clock reloj;

    public Auditor(Puertos.AuditoriaRepositorio repositorio, Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    public void registrar(Alcance quien, UUID sedeId, String accion, String entidad, UUID entidadId, String detalle) {
        repositorio.registrar(RegistroAuditoria.de(quien, sedeId, accion, entidad, entidadId, detalle, reloj.instant()));
    }

    public List<RegistroAuditoria> consultar(Alcance quien, int limite) {
        quien.exigir(Permiso.VER_AUDITORIA);
        return repositorio.recientes(Math.clamp(limite, 1, 500));
    }
}
