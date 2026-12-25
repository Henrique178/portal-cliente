package br.com.proceconta.portal.acesso.service;

/** Pedido de envio do link de senha, atendido depois que a transação é confirmada. */
record EmailSenha(String nome, String email, String link, boolean convite) {

    /** Sem o link, para que ele nunca apareça em log. */
    @Override
    public String toString() {
        return "EmailSenha[convite=" + convite + "]";
    }
}
