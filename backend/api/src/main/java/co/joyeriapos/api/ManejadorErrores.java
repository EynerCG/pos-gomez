package co.joyeriapos.api;

import co.joyeriapos.aplicacion.NoEncontradoException;
import co.joyeriapos.aplicacion.seguridad.AutenticacionFallidaException;
import co.joyeriapos.dominio.seguridad.AccesoDenegadoException;
import co.joyeriapos.dominio.seguridad.FueraDeAlcanceException;
import co.joyeriapos.dominio.comun.ReglaNegocioException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Traduce las excepciones del negocio a respuestas HTTP (RFC 9457). Nunca se ocultan errores. */
@RestControllerAdvice
class ManejadorErrores {

    @ExceptionHandler(NoEncontradoException.class)
    ProblemDetail noEncontrado(NoEncontradoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(AutenticacionFallidaException.class)
    ProblemDetail autenticacion(AutenticacionFallidaException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler(AccesoDenegadoException.class)
    ProblemDetail accesoDenegado(AccesoDenegadoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, e.getMessage());
    }

    /** Recurso de otra sede: 404 para no revelar que existe. */
    @ExceptionHandler(FueraDeAlcanceException.class)
    ProblemDetail fueraDeAlcance(FueraDeAlcanceException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "No encontrado");
    }

    @ExceptionHandler(ReglaNegocioException.class)
    ProblemDetail reglaNegocio(ReglaNegocioException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }
}
