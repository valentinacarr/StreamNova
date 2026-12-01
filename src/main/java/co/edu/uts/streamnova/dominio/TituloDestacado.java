package co.edu.uts.streamnova.dominio;

import jakarta.persistence.*;

/** Título destacado de un plan: título, sinopsis y póster (HU-06, HU-07, RN-12). */
@Entity
@Table(name = "titulo_destacado")
public class TituloDestacado {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id")
    private Plan plan;

    @Column(name = "tmdb_id")
    private Integer tmdbId;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(length = 1000)
    private String sinopsis;

    @Column(name = "poster_url", length = 500)
    private String posterUrl;

    protected TituloDestacado() { }

    TituloDestacado(Plan plan, String titulo, String sinopsis, String posterUrl, Integer tmdbId) {
        this.plan = plan;
        this.titulo = titulo.trim();
        this.sinopsis = sinopsis == null || sinopsis.isBlank() ? null : sinopsis.trim();
        this.posterUrl = posterUrl == null || posterUrl.isBlank() ? null : posterUrl.trim();
        this.tmdbId = tmdbId;
    }

    /** Inicial para el póster de reemplazo cuando no hay imagen. */
    public String getInicial() { return titulo.substring(0, 1).toUpperCase(); }

    public Long getId() { return id; }
    public Plan getPlan() { return plan; }
    public Integer getTmdbId() { return tmdbId; }
    public String getTitulo() { return titulo; }
    public String getSinopsis() { return sinopsis; }
    public String getPosterUrl() { return posterUrl; }
}
