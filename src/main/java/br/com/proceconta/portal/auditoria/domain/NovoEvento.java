package br.com.proceconta.portal.auditoria.domain;

/**
 * Evento a registrar. Não coloque dados pessoais no detalhe além do necessário:
 * a trilha não pode ser corrigida depois.
 */
public record NovoEvento(
        Acao acao, Long usuarioId, Long empresaId, String entidade, Long entidadeId, String detalhe) {

    /** Ação de um usuário sobre a própria conta. */
    public static NovoEvento conta(Acao acao, Long usuarioId) {
        return new NovoEvento(acao, usuarioId, null, "Usuario", usuarioId, null);
    }

    public static NovoEvento usuario(Acao acao, Long autorId, Long usuarioId, String detalhe) {
        return new NovoEvento(acao, autorId, null, "Usuario", usuarioId, detalhe);
    }

    public static NovoEvento empresa(Acao acao, Long autorId, Long empresaId, String detalhe) {
        return new NovoEvento(acao, autorId, empresaId, "Empresa", empresaId, detalhe);
    }
}
