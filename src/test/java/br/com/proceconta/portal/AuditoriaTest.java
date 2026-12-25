package br.com.proceconta.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.auditoria.domain.Acao;
import br.com.proceconta.portal.auditoria.domain.NovoEvento;
import br.com.proceconta.portal.auditoria.service.AuditoriaService;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class AuditoriaTest extends IntegracaoTest {

    @Autowired
    AuditoriaService auditoria;
    @Autowired
    TransactionTemplate transacao;

    @ParameterizedTest
    @ValueSource(strings = {
            "update evento_auditoria set detalhe = 'x'", "delete from evento_auditoria", "truncate evento_auditoria"})
    void bancoRecusaAlteracaoEExclusao(String comando) {
        registrar();
        assertThatThrownBy(() -> jdbc.sql(comando).update()).hasMessageContaining("não pode ser alterada");
    }

    @Test
    void verificacaoAcusaEventoAdulteradoOuRemovido() {
        long primeiro = registrar();
        long segundo = registrar();
        assertThat(primeiraQuebra()).isNull();

        // Simula alguém com acesso total ao banco; tudo é desfeito no fim de cada bloco
        transacao.executeWithoutResult(t -> {
            jdbc.sql("alter table evento_auditoria disable trigger user").update();
            jdbc.sql("update evento_auditoria set usuario_id = null, detalhe = 'x' where id = ?")
                    .param(primeiro).update();
            assertThat(primeiraQuebra()).isEqualTo(primeiro);
            t.setRollbackOnly();
        });
        transacao.executeWithoutResult(t -> {
            jdbc.sql("alter table evento_auditoria disable trigger user").update();
            jdbc.sql("delete from evento_auditoria where id = ?").param(primeiro).update();
            assertThat(primeiraQuebra()).isEqualTo(segundo);
            t.setRollbackOnly();
        });
        assertThat(primeiraQuebra()).isNull();
    }

    @Test
    void gravacoesSimultaneasMantemACorrente() throws Exception {
        List<Callable<Long>> tarefas = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            tarefas.add(this::registrar);
        }
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (var resultado : executor.invokeAll(tarefas)) {
                resultado.get();
            }
        }
        assertThat(primeiraQuebra()).isNull();
    }

    @Test
    void administradorConsultaEVerifica() throws Exception {
        Acesso admin = entrarComo(Perfil.ADMINISTRADOR);
        mvc.perform(get("/auditoria").session(admin.sessao())
                        .param("usuarioId", "" + admin.id()).param("empresaId", "").param("de", "2020-01-01"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Segundo fator ativado")));
        assertThat(jdbc.sql("select count(*) from evento_auditoria where usuario_id = ? and acao = ?")
                .params(admin.id(), "AUDITORIA_CONSULTADA").query(Long.class).single()).isEqualTo(1);
        mvc.perform(post("/auditoria/verificacao").with(csrf()).session(admin.sessao()))
                .andExpect(flash().attribute("sucesso", containsString("Trilha íntegra")));
    }

    private long registrar() {
        return transacao.execute(t -> {
            auditoria.registrar(new NovoEvento(Acao.LOGIN_FALHA, null, null, null, null, "teste"));
            return jdbc.sql("select max(id) from evento_auditoria").query(Long.class).single();
        });
    }

    private Long primeiraQuebra() {
        return jdbc.sql("select evento_auditoria_primeira_quebra()").query(Long.class).optional().orElse(null);
    }
}
