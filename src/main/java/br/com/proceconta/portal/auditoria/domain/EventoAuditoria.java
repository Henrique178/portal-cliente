package br.com.proceconta.portal.auditoria.domain;

import java.time.Instant;

/** Evento como aparece na consulta. A gravação é feita só pelo AuditoriaService. */
public record EventoAuditoria(
        long id, Instant ocorridoEm, String usuario, String empresa, Acao acao,
        String entidade, Long entidadeId, String detalhe, String ip) {
}
