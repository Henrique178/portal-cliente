package br.com.proceconta.portal.auditoria.domain;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public record FiltroAuditoria(
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
        Long empresaId,
        Long usuarioId) {
}
