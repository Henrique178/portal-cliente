package br.com.proceconta.portal.empresas.domain;

import br.com.proceconta.portal.acesso.domain.Usuario;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderBy;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/** Acesso de um usuário de cliente a uma empresa. */
@Entity
public class Vinculo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private Usuario usuario;
    @ManyToOne(fetch = FetchType.LAZY)
    private Empresa empresa;
    @Enumerated(EnumType.STRING)
    private Papel papel;

    /** Vazio para o gestor, que vê todos os setores contratados. */
    @ManyToMany
    @JoinTable(name = "vinculo_setor",
            joinColumns = @JoinColumn(name = "vinculo_id"), inverseJoinColumns = @JoinColumn(name = "setor_id"))
    @OrderBy("nome")
    private Set<Setor> setoresLiberados = new LinkedHashSet<>();

    protected Vinculo() {
    }

    public Vinculo(Usuario usuario, Empresa empresa, Papel papel, Collection<Setor> setoresLiberados) {
        this.usuario = usuario;
        this.empresa = empresa;
        this.papel = papel;
        if (papel == Papel.USUARIO) {
            this.setoresLiberados.addAll(setoresLiberados);
        }
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Papel getPapel() {
        return papel;
    }

    public Set<Setor> getSetoresLiberados() {
        return setoresLiberados;
    }
}
