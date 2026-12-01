package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;

/** Uno de los 5 roles de StreamNova (RN-07). */
@Entity
@Table(name = "rol")
public class Rol {
    public static final String CLIENTE = "CLIENTE";
    public static final String ADMINISTRADOR = "ADMINISTRADOR";
    public static final String GESTOR = "GESTOR";
    public static final String AGENTE = "AGENTE";
    public static final String AUDITOR = "AUDITOR";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    @Column(nullable = false, length = 60)
    private String nombre;

    protected Rol() { }

    public Rol(String codigo, String nombre) {
        this.codigo = codigo;
        this.nombre = nombre;
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
}
