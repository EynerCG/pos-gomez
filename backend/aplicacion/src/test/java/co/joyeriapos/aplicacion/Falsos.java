package co.joyeriapos.aplicacion;

import co.joyeriapos.aplicacion.oro.PuertosOro;
import co.joyeriapos.aplicacion.seguridad.Puertos;
import co.joyeriapos.dominio.oro.Configuracion;
import co.joyeriapos.dominio.oro.CotizacionReferencia;
import co.joyeriapos.dominio.oro.Ley;
import co.joyeriapos.dominio.oro.TarifaCompra;
import co.joyeriapos.dominio.seguridad.Dispositivo;
import co.joyeriapos.dominio.seguridad.RegistroAuditoria;
import co.joyeriapos.dominio.seguridad.Sede;
import co.joyeriapos.dominio.seguridad.Usuario;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Adaptadores en memoria de seguridad y oro: los servicios se prueban sin base de datos ni Spring. */
public final class Falsos {

    private Falsos() {
    }

    /** Reloj que solo avanza cuando la prueba lo pide. */
    public static final class Reloj extends Clock {
        private Instant ahora = Instant.parse("2026-12-01T15:00:00Z");

        public void avanzar(Duration d) {
            ahora = ahora.plus(d);
        }

        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        public Clock withZone(ZoneId zone) {
            return this;
        }

        public Instant instant() {
            return ahora;
        }
    }

    /** "Cifra" anteponiendo un prefijo: suficiente para probar la lógica sin el costo de Argon2. */
    public static final class Cifrador implements Puertos.CifradorContrasenas {
        public String cifrar(String c) {
            return "hash:" + c;
        }

        public boolean coincide(String c, String hash) {
            return ("hash:" + c).equals(hash);
        }
    }

    public static final class Emisor implements Puertos.EmisorTokens {
        public Puertos.TokenAcceso emitir(Usuario u) {
            return new Puertos.TokenAcceso("token-" + u.usuario(), Instant.parse("2026-12-01T15:15:00Z"));
        }
    }

    public static final class Sedes implements Puertos.SedeRepositorio {
        final Map<UUID, Sede> datos = new LinkedHashMap<>();

        public void guardar(Sede s) { datos.put(s.id(), s); }

        public Optional<Sede> porId(UUID id) { return Optional.ofNullable(datos.get(id)); }

        public List<Sede> todas() { return new ArrayList<>(datos.values()); }
    }

    public static final class Usuarios implements Puertos.UsuarioRepositorio {
        final Map<UUID, Usuario> datos = new LinkedHashMap<>();

        public void guardar(Usuario u) { datos.put(u.id(), u); }

        public Optional<Usuario> porId(UUID id) { return Optional.ofNullable(datos.get(id)); }

        public Optional<Usuario> porUsuario(String usuario) {
            return datos.values().stream().filter(u -> u.usuario().equals(usuario)).findFirst();
        }

        public List<Usuario> todos() { return new ArrayList<>(datos.values()); }

        public boolean hayAlguno() { return !datos.isEmpty(); }
    }

    public static final class Sesiones implements Puertos.SesionRepositorio {
        public final Map<UUID, Puertos.Sesion> datos = new LinkedHashMap<>();

        public void guardar(Puertos.Sesion s) { datos.put(s.id(), s); }

        public Optional<Puertos.Sesion> porHash(String hash) {
            return datos.values().stream().filter(s -> s.hashToken().equals(hash)).findFirst();
        }

        public void revocarTodas(UUID usuarioId) {
            datos.replaceAll((id, s) -> s.usuarioId().equals(usuarioId)
                    ? new Puertos.Sesion(s.id(), s.usuarioId(), s.hashToken(), s.creada(), s.expira(), true, s.reemplazadaPor())
                    : s);
        }
    }

    public static final class Dispositivos implements Puertos.DispositivoRepositorio {
        final Map<UUID, Dispositivo> datos = new LinkedHashMap<>();

        public void guardar(Dispositivo d) { datos.put(d.id(), d); }

        public Optional<Dispositivo> porId(UUID id) { return Optional.ofNullable(datos.get(id)); }

        public List<Dispositivo> todos() { return new ArrayList<>(datos.values()); }

        public boolean existePrefijo(String p) { return datos.values().stream().anyMatch(d -> d.prefijo().equals(p)); }
    }

    public static final class Auditoria implements Puertos.AuditoriaRepositorio {
        public final List<RegistroAuditoria> datos = new ArrayList<>();

        public void registrar(RegistroAuditoria r) { datos.add(r); }

        public List<RegistroAuditoria> recientes(int limite) {
            return datos.reversed().stream().limit(limite).toList();
        }
    }

    public static final class Leyes implements PuertosOro.LeyRepositorio {
        final Map<UUID, Ley> datos = new LinkedHashMap<>();

        public void guardar(Ley l) { datos.put(l.id(), l); }

        public Optional<Ley> porId(UUID id) { return Optional.ofNullable(datos.get(id)); }

        public Optional<Ley> porCodigo(String c) {
            return datos.values().stream().filter(l -> l.codigo().equals(c)).findFirst();
        }

        public List<Ley> todas() {
            return datos.values().stream().sorted(Comparator.comparingInt(Ley::orden)).toList();
        }
    }

    public static final class Cotizaciones implements PuertosOro.CotizacionRepositorio {
        final List<CotizacionReferencia> datos = new ArrayList<>();

        public void guardar(CotizacionReferencia c) { datos.add(c); }

        public Optional<CotizacionReferencia> porId(UUID id) {
            return datos.stream().filter(c -> c.id().equals(id)).findFirst();
        }

        public Optional<CotizacionReferencia> ultima() {
            return datos.isEmpty() ? Optional.empty() : Optional.of(datos.getLast());
        }
    }

    public static final class TarifasCompra implements PuertosOro.TarifaCompraRepositorio {
        final List<TarifaCompra> datos = new ArrayList<>();

        public void guardar(TarifaCompra t) { datos.add(t); }

        public Optional<TarifaCompra> vigente(UUID leyId) {
            return historial(leyId, 1).stream().findFirst();
        }

        public List<TarifaCompra> historial(UUID leyId, int limite) {
            return datos.reversed().stream().filter(t -> t.leyId().equals(leyId)).limit(limite).toList();
        }

        public boolean existe(UUID id) { return datos.stream().anyMatch(t -> t.id().equals(id)); }
    }

    public static final class Configuraciones implements PuertosOro.ConfiguracionRepositorio {
        Configuracion dato;

        public Optional<Configuracion> obtener() { return Optional.ofNullable(dato); }

        public void guardar(Configuracion c) { dato = c; }
    }
}
