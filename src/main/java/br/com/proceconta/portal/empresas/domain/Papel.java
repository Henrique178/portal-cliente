package br.com.proceconta.portal.empresas.domain;

/** Papel do cliente em uma empresa. A mesma pessoa pode ser gestora em uma e usuária em outra. */
public enum Papel {
    GESTOR("Gestor"),
    USUARIO("Usuário");

    private final String descricao;

    Papel(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
