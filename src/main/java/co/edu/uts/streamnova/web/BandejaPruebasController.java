package co.edu.uts.streamnova.web;

import co.edu.uts.streamnova.repositorio.CorreoSalienteRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

/**
 * Bandeja de pruebas del servicio de correo simulado (como Mailtrap): muestra todos los
 * correos "enviados". Solo para el entorno local; se apaga con BANDEJA_PRUEBAS=false.
 */
@Controller
public class BandejaPruebasController {

    private final CorreoSalienteRepository correos;
    private final boolean habilitada;

    public BandejaPruebasController(CorreoSalienteRepository correos,
                                    @Value("${streamnova.bandeja-pruebas.habilitada}") boolean habilitada) {
        this.correos = correos;
        this.habilitada = habilitada;
    }

    @GetMapping("/dev/bandeja")
    public String bandeja(Model model) {
        if (!habilitada) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        model.addAttribute("correos", correos.findTop100ByOrderByEnviadoEnDesc());
        return "dev/bandeja";
    }
}
