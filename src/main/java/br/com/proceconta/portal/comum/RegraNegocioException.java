package br.com.proceconta.portal.comum;

/** Pedido recusado por uma regra do portal. A mensagem é mostrada ao usuário. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
