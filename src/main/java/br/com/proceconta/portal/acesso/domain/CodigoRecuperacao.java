package br.com.proceconta.portal.acesso.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

/** Substitui o app autenticador uma única vez, para quem perdeu o celular. */
@Entity
public class CodigoRecuperacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long usuarioId;
    private String codigoHash;
    private Instant usadoEm;

    protected CodigoRecuperacao() {
    }

    public CodigoRecuperacao(Long usuarioId, String codigoHash) {
        this.usuarioId = usuarioId;
        this.codigoHash = codigoHash;
    }

    public void usar(Instant agora) {
        usadoEm = agora;
    }
}
