package br.com.proceconta.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.acesso.domain.Usuario;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

class AcessoTest extends IntegracaoTest {

    @Test
    void visitanteVaiParaOLogin() throws Exception {
        mvc.perform(get("/empresas")).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/login")).andExpect(status().isOk());
    }

    @Test
    void equipeSoEntraDepoisDoSegundoFator() throws Exception {
        Usuario usuario = criarUsuario(Perfil.ADMINISTRADOR);
        MockHttpSession sessao = entrarComSenha(usuario.getEmail());
        for (String caminho : new String[] {"/", "/empresas", "/usuarios", "/auditoria"}) {
            mvc.perform(get(caminho).session(sessao)).andExpect(redirectedUrl("/2fa"));
        }

        Acesso acesso = ativarMfa(usuario, sessao);
        mvc.perform(get("/usuarios").session(sessao)).andExpect(status().isOk());

        MockHttpSession nova = entrarComSenha(acesso.email());
        mvc.perform(get("/empresas").session(nova)).andExpect(redirectedUrl("/2fa"));
        // Só com a senha não dá para cadastrar outro app no lugar do atual
        mvc.perform(get("/2fa/configurar").session(nova)).andExpect(redirectedUrl("/2fa"));
        enviarCodigo("/2fa/configurar", nova, "000000").andExpect(status().is3xxRedirection());

        String codigo = proximoCodigo(acesso.segredo());
        enviarCodigo("/2fa", nova, codigo).andExpect(redirectedUrl("/"));
        mvc.perform(get("/empresas").session(nova)).andExpect(status().isOk());

        MockHttpSession terceira = entrarComSenha(acesso.email());
        enviarCodigo("/2fa", terceira, codigo).andExpect(content().string(containsString("já usado")));
    }

    @Test
    void codigoDeRecuperacaoValeUmaVez() throws Exception {
        Acesso acesso = entrarComo(Perfil.COLABORADOR);
        String codigo = acesso.codigosRecuperacao().getFirst();

        enviarCodigo("/2fa", entrarComSenha(acesso.email()), codigo).andExpect(redirectedUrl("/"));
        enviarCodigo("/2fa", entrarComSenha(acesso.email()), codigo).andExpect(status().isOk());
        assertThat(acoesSobre("Usuario", acesso.id())).contains("MFA_CODIGO_RECUPERACAO_USADO", "MFA_FALHA");
    }

    @Test
    void cincoSenhasErradasBloqueiamPorQuinzeMinutos() throws Exception {
        Usuario usuario = criarUsuario(Perfil.CLIENTE);
        for (int i = 0; i < 5; i++) {
            login(usuario.getEmail(), "errada").andExpect(redirectedUrl("/login?erro"));
        }
        login(usuario.getEmail(), SENHA).andExpect(redirectedUrl("/login?erro"));
        relogio.avancar(Duration.ofMinutes(16));
        login(usuario.getEmail(), SENHA).andExpect(redirectedUrl("/"));
        assertThat(acoesSobre("Usuario", usuario.getId())).containsOnlyOnce("CONTA_BLOQUEADA").endsWith("LOGIN");
    }

    @Test
    void refazerASenhaNaoZeraAsTentativasDoSegundoFator() throws Exception {
        Acesso acesso = entrarComo(Perfil.ADMINISTRADOR);
        for (int i = 0; i < 5; i++) {
            enviarCodigo("/2fa", entrarComSenha(acesso.email()), "000000").andExpect(status().isOk());
        }
        login(acesso.email(), SENHA).andExpect(redirectedUrl("/login?erro"));
    }

    @Test
    void conviteCriaSenhaEOLinkValeUmaVez() throws Exception {
        Acesso admin = entrarComo(Perfil.ADMINISTRADOR);
        String email = UUID.randomUUID() + "@teste.com";
        mvc.perform(post("/usuarios").with(csrf()).session(admin.sessao())
                        .param("nome", "Convidada").param("email", email).param("perfil", "CLIENTE"))
                .andExpect(redirectedUrl("/usuarios"));
        String token = tokenRecebido(email);

        login(email, "").andExpect(redirectedUrl("/login?erro"));
        definirSenha(token, "curta").andExpect(content().string(containsString("pelo menos 12 caracteres")));
        definirSenha(token, SENHA).andExpect(redirectedUrl("/login"));
        definirSenha(token, SENHA + "4").andExpect(content().string(containsString("não vale mais")));
        login(email, SENHA).andExpect(redirectedUrl("/"));
    }

    @Test
    void redefinirASenhaDerrubaSessoesAbertas() throws Exception {
        Acesso cliente = entrarComo(Perfil.CLIENTE);
        pedirRedefinicao(cliente.email());
        String token = tokenRecebido(cliente.email());

        definirSenha(token, "outra-senha-456").andExpect(redirectedUrl("/login"));
        mvc.perform(get("/empresas").session(cliente.sessao())).andExpect(redirectedUrl("/login?encerrada"));
        login(cliente.email(), SENHA).andExpect(redirectedUrl("/login?erro"));
        login(cliente.email(), "outra-senha-456").andExpect(redirectedUrl("/"));
    }

    @Test
    void linkDeRedefinicaoExpira() throws Exception {
        Usuario usuario = criarUsuario(Perfil.CLIENTE);
        pedirRedefinicao(usuario.getEmail());
        String token = tokenRecebido(usuario.getEmail());
        relogio.avancar(Duration.ofMinutes(31));
        definirSenha(token, "outra-senha-456").andExpect(content().string(containsString("não vale mais")));
    }

    @Test
    void redefinicaoRespondeIgualParaEmailDesconhecido() throws Exception {
        pedirRedefinicao("ninguem-" + UUID.randomUUID() + "@teste.com");
        verify(correio, after(300).never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void desativarUsuarioCortaOAcessoNaHora() throws Exception {
        Acesso admin = entrarComo(Perfil.ADMINISTRADOR);
        Acesso cliente = entrarComo(Perfil.CLIENTE);
        mvc.perform(post("/usuarios/" + cliente.id()).with(csrf()).session(admin.sessao())
                .param("nome", "Pessoa").param("_ativo", "on")).andExpect(status().is3xxRedirection());

        mvc.perform(get("/empresas").session(cliente.sessao())).andExpect(redirectedUrl("/login?encerrada"));
        login(cliente.email(), SENHA).andExpect(redirectedUrl("/login?erro"));
    }

    @Test
    void administradorNaoDesativaASiMesmo() throws Exception {
        Acesso admin = entrarComo(Perfil.ADMINISTRADOR);
        mvc.perform(post("/usuarios/" + admin.id()).with(csrf()).session(admin.sessao())
                .param("nome", "Pessoa").param("_ativo", "on")).andExpect(status().is3xxRedirection());
        assertThat(usuarios.findById(admin.id()).orElseThrow().isAtivo()).isTrue();
    }

    @Test
    void administradorReiniciaOSegundoFatorDeOutraPessoa() throws Exception {
        Acesso admin = entrarComo(Perfil.ADMINISTRADOR);
        Acesso colaborador = entrarComo(Perfil.COLABORADOR);
        mvc.perform(post("/usuarios/" + colaborador.id() + "/2fa/reinicio").with(csrf()).session(admin.sessao()))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get("/empresas").session(colaborador.sessao())).andExpect(redirectedUrl("/login?encerrada"));
        MockHttpSession nova = entrarComSenha(colaborador.email());
        mvc.perform(get("/2fa").session(nova)).andExpect(redirectedUrl("/2fa/configurar"));
    }

    @Test
    void clientePodeAtivarOSegundoFator() throws Exception {
        Acesso cliente = entrarComo(Perfil.CLIENTE);
        ativarMfa(cliente.usuario(), cliente.sessao());
        mvc.perform(get("/empresas").session(cliente.sessao())).andExpect(status().isOk());
        mvc.perform(get("/empresas").session(entrarComSenha(cliente.email()))).andExpect(redirectedUrl("/2fa"));
    }

    private ResultActions definirSenha(String token, String senha) throws Exception {
        return mvc.perform(post("/senha").with(csrf())
                .param("token", token).param("senha", senha).param("confirmacao", senha));
    }

    private void pedirRedefinicao(String email) throws Exception {
        mvc.perform(post("/esqueci-senha").with(csrf()).param("email", email)).andExpect(redirectedUrl("/login"));
    }
}
