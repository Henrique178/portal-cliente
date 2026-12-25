package br.com.proceconta.portal.empresas.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OrderBy;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
public class Empresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String cnpj;
    private String razaoSocial;
    @Enumerated(EnumType.STRING)
    private Regime regime;
    private boolean ativa = true;
    private Instant criadaEm;

    /** Setores contratados. */
    @ManyToMany
    @JoinTable(name = "empresa_setor",
            joinColumns = @JoinColumn(name = "empresa_id"), inverseJoinColumns = @JoinColumn(name = "setor_id"))
    @OrderBy("nome")
    private Set<Setor> setores = new LinkedHashSet<>();

    protected Empresa() {
    }

    public Empresa(String cnpj, Instant criadaEm) {
        this.cnpj = cnpj;
        this.criadaEm = criadaEm;
    }

    public void alterar(String razaoSocial, Regime regime, boolean ativa, Collection<Setor> setores) {
        this.razaoSocial = razaoSocial.strip();
        this.regime = regime;
        this.ativa = ativa;
        this.setores.retainAll(setores);
        this.setores.addAll(setores);
    }

    public String getCnpjFormatado() {
        return Cnpj.formatar(cnpj);
    }

    public Long getId() {
        return id;
    }

    public String getCnpj() {
        return cnpj;
    }

    public String getRazaoSocial() {
        return razaoSocial;
    }

    public Regime getRegime() {
        return regime;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public Set<Setor> getSetores() {
        return setores;
    }
}
