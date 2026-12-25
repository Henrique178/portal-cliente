package br.com.proceconta.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.empresas.domain.Cnpj;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class EmpresasTest extends IntegracaoTest {

    private Acesso admin;
    private long fiscal;
    private long dp;
    private long contabil;

    @BeforeEach
    void preparar() throws Exception {
        admin = entrarComo(Perfil.ADMINISTRADOR);
        fiscal = setor("Fiscal");
        dp = setor("DP");
        contabil = setor("Contábil");
    }

    @Test
    void cadastroValidaCnpjENaoRepete() throws Exception {
        String cnpj = novoCnpj();
        cadastrar(cnpj, "Padaria").andExpect(status().is3xxRedirection());
        cadastrar(Cnpj.formatar(cnpj), "Outra").andExpect(content().string(containsString("Já existe uma empresa")));
        cadastrar("11.222.333/0001-82", "Outra").andExpect(content().string(containsString("CNPJ inválido")));
    }

    @Test
    void colaboradorSoVeASuaCarteira() throws Exception {
        long minha = novaEmpresa();
        long alheia = novaEmpresa();
        Acesso colaborador = entrarComo(Perfil.COLABORADOR);
        enviar("/empresas/" + minha + "/carteira", "colaboradorId", colaborador.id(), "setorId", fiscal);

        verificarIsolamento(colaborador, minha, alheia);
        mvc.perform(get("/empresas/" + minha).session(colaborador.sessao()))
                .andExpect(content().string(containsString(">Fiscal<")))
                .andExpect(content().string(not(containsString(">DP<"))));

        String remocao = extrair(conteudo(mvc.perform(get("/empresas/" + minha).session(admin.sessao()))),
                "action=\"(/empresas/\\d+/carteira/\\d+/remocao)\"");
        enviar(remocao);
        mvc.perform(get("/empresas/" + minha).session(colaborador.sessao())).andExpect(status().isNotFound());
        assertThat(acoesSobre("Empresa", minha)).contains("CARTEIRA_INCLUIDA", "CARTEIRA_REMOVIDA");
    }

    @Test
    void clienteUsuarioSoVeSetoresLiberadosEGestorVeTodos() throws Exception {
        long minha = novaEmpresa();
        long alheia = novaEmpresa();
        Acesso usuario = entrarComo(Perfil.CLIENTE);
        Acesso gestor = entrarComo(Perfil.CLIENTE);
        enviar("/empresas/" + minha + "/vinculos", "usuarioId", usuario.id(), "papel", "USUARIO", "setorIds", dp);
        enviar("/empresas/" + minha + "/vinculos", "usuarioId", gestor.id(), "papel", "GESTOR");

        verificarIsolamento(usuario, minha, alheia);
        verificarIsolamento(gestor, minha, alheia);
        mvc.perform(get("/empresas/" + minha).session(usuario.sessao()))
                .andExpect(content().string(containsString(">DP<")))
                .andExpect(content().string(not(containsString(">Fiscal<"))));
        mvc.perform(get("/empresas/" + minha).session(gestor.sessao()))
                .andExpect(content().string(containsString(">DP<")))
                .andExpect(content().string(containsString(">Fiscal<")));
    }

    @Test
    void empresaInativaSomeParaQuemNaoEAdministrador() throws Exception {
        long id = novaEmpresa();
        Acesso cliente = entrarComo(Perfil.CLIENTE);
        enviar("/empresas/" + id + "/vinculos", "usuarioId", cliente.id(), "papel", "GESTOR");
        enviar("/empresas/" + id, "razaoSocial", "Empresa", "regime", "MEI", "setorIds", fiscal, "_ativa", "on");

        mvc.perform(get("/empresas/" + id).session(cliente.sessao())).andExpect(status().isNotFound());
        mvc.perform(get("/empresas/" + id).session(admin.sessao())).andExpect(status().isOk());
    }

    @Test
    void carteiraRecusaSetorNaoContratadoESetorEmUsoNaoSai() throws Exception {
        long id = novaEmpresa();
        Acesso colaborador = entrarComo(Perfil.COLABORADOR);
        enviar("/empresas/" + id + "/carteira", "colaboradorId", colaborador.id(), "setorId", contabil)
                .andExpect(flash().attribute("erro", containsString("não contratou")));
        enviar("/empresas/" + id + "/carteira", "colaboradorId", colaborador.id(), "setorId", fiscal)
                .andExpect(flash().attributeExists("sucesso"));

        mvc.perform(formulario("/empresas/" + id, "razaoSocial", "Empresa", "regime", "MEI",
                        "setorIds", dp, "ativa", "true"))
                .andExpect(content().string(containsString("Antes de tirar um setor contratado")));
    }

    @Test
    void soAdministradorAdministra() throws Exception {
        long id = novaEmpresa();
        Acesso colaborador = entrarComo(Perfil.COLABORADOR);
        Acesso cliente = entrarComo(Perfil.CLIENTE);
        enviar("/empresas/" + id + "/carteira", "colaboradorId", colaborador.id(), "setorId", fiscal);
        enviar("/empresas/" + id + "/vinculos", "usuarioId", cliente.id(), "papel", "GESTOR");

        for (Acesso acesso : new Acesso[] {colaborador, cliente}) {
            for (String caminho : new String[] {
                    "/usuarios", "/usuarios/novo", "/usuarios/" + admin.id(), "/auditoria", "/empresas/nova",
                    "/empresas/" + id + "/editar"}) {
                mvc.perform(get(caminho).session(acesso.sessao())).andExpect(status().isForbidden());
            }
            for (String caminho : new String[] {
                    "/usuarios", "/usuarios/" + admin.id(), "/usuarios/" + admin.id() + "/2fa/reinicio",
                    "/usuarios/" + admin.id() + "/convite", "/auditoria/verificacao", "/empresas",
                    "/empresas/" + id}) {
                mvc.perform(post(caminho).with(csrf()).session(acesso.sessao())).andExpect(status().isForbidden());
            }
            mvc.perform(post("/empresas/" + id + "/carteira").with(csrf()).session(acesso.sessao())
                            .param("colaboradorId", "" + colaborador.id()).param("setorId", "" + dp))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/empresas/" + id + "/vinculos").with(csrf()).session(acesso.sessao())
                            .param("usuarioId", "" + cliente.id()).param("papel", "GESTOR"))
                    .andExpect(status().isForbidden());
        }
    }

    private void verificarIsolamento(Acesso acesso, long minha, long alheia) throws Exception {
        mvc.perform(get("/empresas").session(acesso.sessao()))
                .andExpect(content().string(containsString("/empresas/" + minha + "\"")))
                .andExpect(content().string(not(containsString("/empresas/" + alheia + "\""))));
        mvc.perform(get("/empresas/" + minha).session(acesso.sessao())).andExpect(status().isOk());
        mvc.perform(get("/empresas/" + alheia).session(acesso.sessao())).andExpect(status().isNotFound());
    }

    private long setor(String nome) {
        return jdbc.sql("select id from setor where nome = ?").param(nome).query(Long.class).single();
    }

    /** Empresa com os setores Fiscal e DP. */
    private long novaEmpresa() throws Exception {
        String destino = cadastrar(novoCnpj(), "Empresa").andReturn().getResponse().getRedirectedUrl();
        return Long.parseLong(destino.substring(destino.lastIndexOf('/') + 1));
    }

    private ResultActions cadastrar(String cnpj, String razaoSocial) throws Exception {
        return mvc.perform(formulario("/empresas", "cnpj", cnpj, "razaoSocial", razaoSocial,
                "regime", "SIMPLES_NACIONAL", "setorIds", fiscal, "setorIds", dp, "ativa", "true"));
    }

    private ResultActions enviar(String caminho, Object... campos) throws Exception {
        return mvc.perform(formulario(caminho, campos)).andExpect(status().is3xxRedirection());
    }

    private MockHttpServletRequestBuilder formulario(String caminho, Object... campos) {
        MockHttpServletRequestBuilder pedido = post(caminho).with(csrf()).session(admin.sessao());
        for (int i = 0; i < campos.length; i += 2) {
            pedido.param(campos[i].toString(), campos[i + 1].toString());
        }
        return pedido;
    }

    private static String novoCnpj() {
        String base = "%012d".formatted(ThreadLocalRandom.current().nextLong(1, 999_999_999_999L));
        for (int digitos = 0; digitos < 100; digitos++) {
            var cnpj = Cnpj.normalizar(base + "%02d".formatted(digitos));
            if (cnpj.isPresent()) {
                return cnpj.get();
            }
        }
        throw new IllegalStateException();
    }
}
