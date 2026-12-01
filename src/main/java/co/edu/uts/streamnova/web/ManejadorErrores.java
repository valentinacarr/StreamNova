package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.dominio.CodigoError;
import co.edu.uts.streamnova.dominio.ReglaNegocioException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.NoSuchElementException;

/** Muestra los códigos de error de la especificación en una página amable. */
@ControllerAdvice
public class ManejadorErrores {

    @ExceptionHandler(ReglaNegocioException.class)
    public String reglaNegocio(ReglaNegocioException e, Model model, HttpServletResponse res) {
        res.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        model.addAttribute("error", e.getCodigo());
        return "error-negocio";
    }

    @ExceptionHandler(NoSuchElementException.class)
    public String noEncontrado(Model model, HttpServletResponse res) {
        res.setStatus(HttpServletResponse.SC_NOT_FOUND);
        model.addAttribute("error", CodigoError.SIN_RESULTADOS);
        return "error-negocio";
    }
}
