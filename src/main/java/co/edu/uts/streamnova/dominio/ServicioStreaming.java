package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;

@Entity
@Table(name = "servicio_streaming")
public class ServicioStreaming {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String nombre;

    protected ServicioStreaming() { }

    public ServicioStreaming(String nombre) { this.nombre = nombre.trim(); }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
}
