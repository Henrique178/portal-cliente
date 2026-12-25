package br.com.proceconta.portal.acesso.domain;

/** Tipo de conta. Para clientes, o papel (gestor ou usuário) é definido por empresa, no vínculo. */
public enum Perfil {
    ADMINISTRADOR("Administrador"),
    COLABORADOR("Colaborador"),
    CLIENTE("Cliente");

    private final String descricao;

    Perfil(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    /** A equipe do escritório é obrigada a usar segundo fator. */
    public boolean isEquipe() {
        return this != CLIENTE;
    }
}
