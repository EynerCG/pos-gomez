package co.joyeriapos.persistencia.seguridad;

import co.joyeriapos.aplicacion.seguridad.Puertos;
import co.joyeriapos.dominio.seguridad.Dispositivo;
import co.joyeriapos.dominio.seguridad.RegistroAuditoria;
import co.joyeriapos.dominio.seguridad.Rol;
import co.joyeriapos.dominio.seguridad.Sede;
import co.joyeriapos.dominio.seguridad.Usuario;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static co.joyeriapos.persistencia.seguridad.Entidades.instante;
import static co.joyeriapos.persistencia.seguridad.Entidades.ms;
import static co.joyeriapos.persistencia.seguridad.Entidades.texto;
import static co.joyeriapos.persistencia.seguridad.Entidades.uuid;

/** Adaptadores JPA de los puertos de seguridad. Iguales en la nube (PostgreSQL) y en la caja (SQLite). */
@Configuration
public class RepositoriosSeguridad {

    @Bean
    Puertos.SedeRepositorio sedeRepositorio(SedeJpa jpa) {
        return new Puertos.SedeRepositorio() {
            public void guardar(Sede s) {
                SedeEntidad e = jpa.findById(s.id().toString()).orElseGet(SedeEntidad::new);
                e.id = s.id().toString();
                e.nombre = s.nombre();
                e.direccion = s.direccion();
                e.activa = s.activa();
                jpa.save(e);
            }

            public Optional<Sede> porId(UUID id) {
                return jpa.findById(id.toString()).map(RepositoriosSeguridad::sede);
            }

            public List<Sede> todas() {
                return jpa.findAll().stream().map(RepositoriosSeguridad::sede).toList();
            }
        };
    }

    @Bean
    Puertos.UsuarioRepositorio usuarioRepositorio(UsuarioJpa jpa) {
        return new Puertos.UsuarioRepositorio() {
            public void guardar(Usuario u) {
                UsuarioEntidad e = jpa.findById(u.id().toString()).orElseGet(UsuarioEntidad::new);
                e.id = u.id().toString();
                e.usuario = u.usuario();
                e.nombre = u.nombre();
                e.hashContrasena = u.hashContrasena();
                e.rol = u.rol().name();
                e.sedeId = texto(u.sedeId());
                e.activo = u.activo();
                e.intentosFallidos = u.intentosFallidos();
                e.bloqueadoHastaMs = ms(u.bloqueadoHasta());
                e.actualizadoMs = u.actualizado().toEpochMilli();
                jpa.save(e);
            }

            public Optional<Usuario> porId(UUID id) {
                return jpa.findById(id.toString()).map(RepositoriosSeguridad::usuario);
            }

            public Optional<Usuario> porUsuario(String usuario) {
                return jpa.findByUsuario(usuario).map(RepositoriosSeguridad::usuario);
            }

            public List<Usuario> todos() {
                return jpa.findAll().stream().map(RepositoriosSeguridad::usuario).toList();
            }

            public boolean hayAlguno() {
                return jpa.count() > 0;
            }
        };
    }

    @Bean
    Puertos.SesionRepositorio sesionRepositorio(SesionJpa jpa) {
        return new Puertos.SesionRepositorio() {
            public void guardar(Puertos.Sesion s) {
                SesionEntidad e = jpa.findById(s.id().toString()).orElseGet(SesionEntidad::new);
                e.id = s.id().toString();
                e.usuarioId = s.usuarioId().toString();
                e.hashToken = s.hashToken();
                e.creadaMs = s.creada().toEpochMilli();
                e.expiraMs = s.expira().toEpochMilli();
                e.revocada = s.revocada();
                e.reemplazadaPor = texto(s.reemplazadaPor());
                jpa.save(e);
            }

            public Optional<Puertos.Sesion> porHash(String hashToken) {
                return jpa.findByHashToken(hashToken).map(e -> new Puertos.Sesion(uuid(e.id), uuid(e.usuarioId),
                        e.hashToken, instante(e.creadaMs), instante(e.expiraMs), e.revocada, uuid(e.reemplazadaPor)));
            }

            public void revocarTodas(UUID usuarioId) {
                jpa.revocarTodas(usuarioId.toString());
            }
        };
    }

    @Bean
    Puertos.DispositivoRepositorio dispositivoRepositorio(DispositivoJpa jpa) {
        return new Puertos.DispositivoRepositorio() {
            public void guardar(Dispositivo d) {
                DispositivoEntidad e = jpa.findById(d.id().toString()).orElseGet(DispositivoEntidad::new);
                e.id = d.id().toString();
                e.nombre = d.nombre();
                e.sedeId = d.sedeId().toString();
                e.prefijo = d.prefijo();
                e.hashSecreto = d.hashSecreto();
                e.revocado = d.revocado();
                e.registradoMs = d.registrado().toEpochMilli();
                e.ultimaSincronizacionMs = ms(d.ultimaSincronizacion());
                jpa.save(e);
            }

            public Optional<Dispositivo> porId(UUID id) {
                return jpa.findById(id.toString()).map(RepositoriosSeguridad::dispositivo);
            }

            public List<Dispositivo> todos() {
                return jpa.findAll().stream().map(RepositoriosSeguridad::dispositivo).toList();
            }

            public boolean existePrefijo(String prefijo) {
                return jpa.existsByPrefijo(prefijo);
            }
        };
    }

    @Bean
    Puertos.AuditoriaRepositorio auditoriaRepositorio(AuditoriaJpa jpa) {
        return new Puertos.AuditoriaRepositorio() {
            public void registrar(RegistroAuditoria r) {
                AuditoriaEntidad e = new AuditoriaEntidad();
                e.id = r.id().toString();
                e.fechaMs = r.fecha().toEpochMilli();
                e.usuarioId = texto(r.usuarioId());
                e.sedeId = texto(r.sedeId());
                e.accion = r.accion();
                e.entidad = r.entidad();
                e.entidadId = texto(r.entidadId());
                e.detalle = r.detalle().length() > 1000 ? r.detalle().substring(0, 1000) : r.detalle();
                jpa.save(e);
            }

            public List<RegistroAuditoria> recientes(int limite) {
                return jpa.findAllByOrderByFechaMsDesc(PageRequest.of(0, limite)).stream()
                        .map(e -> new RegistroAuditoria(uuid(e.id), instante(e.fechaMs), uuid(e.usuarioId),
                                uuid(e.sedeId), e.accion, e.entidad, uuid(e.entidadId), e.detalle))
                        .toList();
            }
        };
    }

    static Sede sede(SedeEntidad e) {
        return new Sede(uuid(e.id), e.nombre, e.direccion, e.activa);
    }

    static Usuario usuario(UsuarioEntidad e) {
        return new Usuario(uuid(e.id), e.usuario, e.nombre, e.hashContrasena, Rol.valueOf(e.rol), uuid(e.sedeId),
                e.activo, e.intentosFallidos, instante(e.bloqueadoHastaMs), instante(e.actualizadoMs));
    }

    static Dispositivo dispositivo(DispositivoEntidad e) {
        return new Dispositivo(uuid(e.id), e.nombre, uuid(e.sedeId), e.prefijo, e.hashSecreto, e.revocado,
                instante(e.registradoMs), instante(e.ultimaSincronizacionMs));
    }
}
