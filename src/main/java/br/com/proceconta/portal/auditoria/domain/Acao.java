package br.com.proceconta.portal.auditoria.domain;

public enum Acao {
    LOGIN("Entrou no portal"),
    LOGIN_AGUARDANDO_2FA("Senha aceita, aguardando segundo fator"),
    LOGIN_FALHA("Falha de login"),
    LOGOUT("Saiu do portal"),
    CONTA_BLOQUEADA("Acesso bloqueado por tentativas"),
    MFA_FALHA("Código de segundo fator inválido"),
    MFA_ATIVADO("Segundo fator ativado"),
    MFA_REINICIADO("Segundo fator reiniciado"),
    MFA_CODIGO_RECUPERACAO_USADO("Código de recuperação usado"),
    CONVITE_ENVIADO("Convite enviado"),
    SENHA_REDEFINICAO_PEDIDA("Redefinição de senha pedida"),
    SENHA_DEFINIDA("Senha definida"),
    USUARIO_CRIADO("Usuário criado"),
    USUARIO_ALTERADO("Usuário alterado"),
    EMPRESA_CRIADA("Empresa criada"),
    EMPRESA_ALTERADA("Empresa alterada"),
    EMPRESA_VISUALIZADA("Empresa visualizada"),
    CARTEIRA_INCLUIDA("Carteira: colaborador incluído"),
    CARTEIRA_REMOVIDA("Carteira: colaborador removido"),
    VINCULO_INCLUIDO("Cliente vinculado à empresa"),
    VINCULO_REMOVIDO("Cliente desvinculado da empresa"),
    AUDITORIA_CONSULTADA("Auditoria consultada");

    private final String descricao;

    Acao(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
