package co.edu.uts.streamnova.dominio;

public class ReglaNegocioException extends RuntimeException {
    private final CodigoError codigo;

    public ReglaNegocioException(CodigoError codigo) {
        super(codigo.name());
        this.codigo = codigo;
    }

    public CodigoError getCodigo() { return codigo; }
}
