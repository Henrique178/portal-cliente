package br.com.proceconta.portal.acesso.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Duration;
import java.time.Instant;

/** Link de uso único para criar ou redefinir a senha. */
@Entity
public class TokenSenha {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long usuarioId;
    private String tokenHash;
    private Instant criadoEm;
    private Instant expiraEm;
    private Instant usadoEm;

    protected TokenSenha() {
    }

    public TokenSenha(Long usuarioId, String tokenHash, Instant criadoEm, Duration validade) {
        this.usuarioId = usuarioId;
        this.tokenHash = tokenHash;
        this.criadoEm = criadoEm;
        this.expiraEm = criadoEm.plus(validade);
    }

    public boolean isValido(Instant agora) {
        return usadoEm == null && agora.isBefore(expiraEm);
    }

    public Long getUsuarioId() {
        return usuarioId;
    }
}
