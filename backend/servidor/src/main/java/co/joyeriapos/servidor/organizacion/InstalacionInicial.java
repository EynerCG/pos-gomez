package co.joyeriapos.servidor.organizacion;

import co.joyeriapos.aplicacion.seguridad.Puertos;
import co.joyeriapos.aplicacion.seguridad.ServicioOrganizacion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea el primer dueño al arrancar la nube, solo si no hay ningún usuario y si están configuradas
 * POS_DUENO_USUARIO y POS_DUENO_CONTRASENA. No hay endpoint público de instalación: nadie puede
 * "reclamar" el sistema desde internet.
 */
@Component
class InstalacionInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InstalacionInicial.class);

    private final ServicioOrganizacion organizacion;
    private final Puertos.UsuarioRepositorio usuarios;
    private final String usuario;
    private final String nombre;
    private final String contrasena;

    InstalacionInicial(ServicioOrganizacion organizacion, Puertos.UsuarioRepositorio usuarios,
                       @Value("${pos.instalacion.usuario:}") String usuario,
                       @Value("${pos.instalacion.nombre:Dueño}") String nombre,
                       @Value("${pos.instalacion.contrasena:}") String contrasena) {
        this.organizacion = organizacion;
        this.usuarios = usuarios;
        this.usuario = usuario;
        this.nombre = nombre;
        this.contrasena = contrasena;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.hayAlguno()) {
            return;
        }
        if (usuario.isBlank() || contrasena.isBlank()) {
            log.warn("No hay usuarios. Configura POS_DUENO_USUARIO y POS_DUENO_CONTRASENA para crear el dueño.");
            return;
        }
        organizacion.instalarDueno(usuario, nombre, contrasena);
        log.info("Dueño inicial creado: {}. Cambia la contraseña y quita POS_DUENO_CONTRASENA.", usuario);
    }
}
