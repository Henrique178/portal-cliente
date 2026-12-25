package br.com.proceconta.portal.auditoria.service;

import br.com.proceconta.portal.auditoria.domain.Acao;
import br.com.proceconta.portal.auditoria.domain.EventoAuditoria;
import br.com.proceconta.portal.auditoria.domain.FiltroAuditoria;
import br.com.proceconta.portal.auditoria.domain.NovoEvento;
import br.com.proceconta.portal.comum.Formatador;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Trilha de auditoria. O banco numera, data e encadeia os eventos (ver a migração V1)
 * e recusa alteração ou exclusão.
 */
@Service
public class AuditoriaService {

    public static final int TAMANHO_PAGINA = 50;

    private static final String CONSULTA = """
            select e.id, e.ocorrido_em, u.nome as usuario, em.razao_social as empresa, e.acao,
                   e.entidade, e.entidade_id, e.detalhe, e.ip
            from evento_auditoria e
            left join usuario u on u.id = e.usuario_id
            left join empresa em on em.id = e.empresa_id
            where (cast(:de as timestamptz) is null or e.ocorrido_em >= :de)
              and (cast(:ate as timestamptz) is null or e.ocorrido_em < :ate)
              and (cast(:empresaId as bigint) is null or e.empresa_id = :empresaId)
              and (cast(:usuarioId as bigint) is null or e.usuario_id = :usuarioId)
            order by e.id desc
            limit :limite offset :inicio
            """;

    private final JdbcClient jdbc;

    public AuditoriaService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Grava na mesma transação da ação registrada: se uma falhar, a outra também não acontece.
     * Chame no fim da operação, porque a gravação segura a fila da trilha até o commit.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(NovoEvento evento) {
        HttpServletRequest requisicao = requisicaoAtual();
        jdbc.sql("""
                        insert into evento_auditoria
                            (usuario_id, empresa_id, acao, entidade, entidade_id, detalhe, ip, user_agent)
                        values (:usuarioId, :empresaId, :acao, :entidade, :entidadeId, :detalhe, :ip, :userAgent)
                        """)
                .param("usuarioId", evento.usuarioId(), Types.BIGINT)
                .param("empresaId", evento.empresaId(), Types.BIGINT)
                .param("acao", evento.acao().name())
                .param("entidade", evento.entidade(), Types.VARCHAR)
                .param("entidadeId", evento.entidadeId(), Types.BIGINT)
                .param("detalhe", limitar(evento.detalhe(), 1000), Types.VARCHAR)
                .param("ip", requisicao == null ? null : requisicao.getRemoteAddr(), Types.VARCHAR)
                .param("userAgent",
                        requisicao == null ? null : limitar(requisicao.getHeader("User-Agent"), 255), Types.VARCHAR)
                .update();
    }

    /** Devolve até uma linha além da página, para indicar que há mais. */
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Transactional(readOnly = true)
    public List<EventoAuditoria> consultar(FiltroAuditoria filtro, int pagina) {
        return jdbc.sql(CONSULTA)
                .param("de", inicioDoDia(filtro.de()), Types.TIMESTAMP)
                .param("ate", inicioDoDia(filtro.ate() == null ? null : filtro.ate().plusDays(1)), Types.TIMESTAMP)
                .param("empresaId", filtro.empresaId(), Types.BIGINT)
                .param("usuarioId", filtro.usuarioId(), Types.BIGINT)
                .param("limite", TAMANHO_PAGINA + 1)
                .param("inicio", (long) pagina * TAMANHO_PAGINA)
                .query((linha, n) -> new EventoAuditoria(
                        linha.getLong("id"), linha.getTimestamp("ocorrido_em").toInstant(),
                        linha.getString("usuario"), linha.getString("empresa"),
                        Acao.valueOf(linha.getString("acao")), linha.getString("entidade"),
                        linha.getObject("entidade_id", Long.class), linha.getString("detalhe"),
                        linha.getString("ip")))
                .list();
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public void registrarConsulta(Long usuarioId) {
        registrar(new NovoEvento(Acao.AUDITORIA_CONSULTADA, usuarioId, null, null, null, null));
    }

    /** Recalcula a corrente de hashes. Vazio quando está íntegra; senão, o primeiro evento com problema. */
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Transactional(readOnly = true)
    public Optional<Long> primeiraQuebra() {
        return jdbc.sql("select evento_auditoria_primeira_quebra()").query(Long.class).optional();
    }

    private static Timestamp inicioDoDia(LocalDate dia) {
        return dia == null ? null : Timestamp.from(dia.atStartOfDay(Formatador.FUSO).toInstant());
    }

    private static String limitar(String texto, int maximo) {
        if (texto == null) {
            return null;
        }
        // O PostgreSQL não aceita o caractere nulo em textos
        String limpo = texto.replace("\0", "");
        return limpo.length() <= maximo ? limpo : limpo.substring(0, maximo);
    }

    private static HttpServletRequest requisicaoAtual() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos
                ? atributos.getRequest() : null;
    }
}
