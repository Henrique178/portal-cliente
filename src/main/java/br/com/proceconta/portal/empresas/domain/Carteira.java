package br.com.proceconta.portal.empresas.domain;

import br.com.proceconta.portal.acesso.domain.Usuario;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** Um colaborador atende uma empresa em um setor. */
@Entity
public class Carteira {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    private Usuario colaborador;
    @ManyToOne(fetch = FetchType.LAZY)
    private Empresa empresa;
    @ManyToOne(fetch = FetchType.LAZY)
    private Setor setor;

    protected Carteira() {
    }

    public Carteira(Usuario colaborador, Empresa empresa, Setor setor) {
        this.colaborador = colaborador;
        this.empresa = empresa;
        this.setor = setor;
    }

    public Long getId() {
        return id;
    }

    public Usuario getColaborador() {
        return colaborador;
    }

    public Setor getSetor() {
        return setor;
    }
}
