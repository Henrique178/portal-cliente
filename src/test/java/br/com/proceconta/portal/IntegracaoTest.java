package br.com.proceconta.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.acesso.domain.Usuario;
import br.com.proceconta.portal.acesso.repository.UsuarioRepository;
import br.com.proceconta.portal.acesso.service.TotpTest;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Base dos testes de ponta a ponta, com PostgreSQL de verdade. A trilha de auditoria não pode ser limpa,
 * então cada teste cria os próprios dados, com nomes únicos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegracaoTest.Config.class)
abstract class IntegracaoTest {

    static final String SENHA = "senha-de-teste-123";

    @TestConfiguration
    static class Config {
        @Bean
        @Primary
        RelogioTeste relogioTeste() {
            return new RelogioTeste();
        }
    }

    record Acesso(Usuario usuario, String segredo, List<String> codigosRecuperacao, MockHttpSession sessao) {
        Long id() {
            return usuario.getId();
        }

        String email() {
            return usuario.getEmail();
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    PasswordEncoder codificador;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    RelogioTeste relogio;
    @MockitoBean
    JavaMailSender correio;

    Usuario criarUsuario(Perfil perfil) {
        String unico = UUID.randomUUID().toString();
        Usuario usuario = new Usuario("Pessoa " + unico, unico + "@teste.com", perfil, relogio.instant());
        usuario.definirSenha(codificador.encode(SENHA));
        return usuarios.save(usuario);
    }

    /** Usuário já logado. A equipe passa pela ativação real do segundo fator. */
    Acesso entrarComo(Perfil perfil) throws Exception {
        Usuario usuario = criarUsuario(perfil);
        MockHttpSession sessao = entrarComSenha(usuario.getEmail());
        return perfil.isEquipe() ? ativarMfa(usuario, sessao) : new Acesso(usuario, null, List.of(), sessao);
    }

    MockHttpSession entrarComSenha(String email) throws Exception {
        return sessaoDe(login(email, SENHA).andExpect(redirectedUrl("/")));
    }

    ResultActions login(String email, String senha) throws Exception {
        return mvc.perform(post("/login").with(csrf()).param("email", email).param("senha", senha));
    }

    Acesso ativarMfa(Usuario usuario, MockHttpSession sessao) throws Exception {
        String pagina = conteudo(mvc.perform(get("/2fa/configurar").session(sessao)).andExpect(status().isOk()));
        String segredo = extrair(pagina, "<code>([A-Z2-7]+)</code>");
        String codigos = conteudo(enviarCodigo("/2fa/configurar", sessao, codigoAtual(segredo))
                .andExpect(status().isOk()));
        List<String> recuperacao = Pattern.compile("<code>([A-Z2-7-]+)</code>").matcher(codigos)
                .results().map(r -> r.group(1)).toList();
        assertThat(recuperacao).hasSize(8);
        return new Acesso(usuario, segredo, recuperacao, sessao);
    }

    ResultActions enviarCodigo(String caminho, MockHttpSession sessao, String codigo) throws Exception {
        return mvc.perform(post(caminho).with(csrf()).session(sessao).param("codigo", codigo));
    }

    String codigoAtual(String segredo) {
        return TotpTest.codigoPara(segredo, relogio.instant());
    }

    String proximoCodigo(String segredo) {
        relogio.avancar(Duration.ofSeconds(30));
        return codigoAtual(segredo);
    }

    /** Token do último link de senha enviado por e-mail. */
    String tokenRecebido(String email) {
        ArgumentCaptor<SimpleMailMessage> mensagens = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correio, timeout(5000).atLeastOnce()).send(mensagens.capture());
        SimpleMailMessage ultima = mensagens.getAllValues().getLast();
        assertThat(ultima.getTo()).containsExactly(email);
        clearInvocations(correio);
        return extrair(ultima.getText(), "http://portal\\.teste/senha\\?token=(\\S+)");
    }

    List<String> acoesSobre(String entidade, Long id) {
        return jdbc.sql("select acao from evento_auditoria where entidade = ? and entidade_id = ? order by id")
                .params(entidade, id).query(String.class).list();
    }

    static MockHttpSession sessaoDe(ResultActions resultado) {
        return (MockHttpSession) resultado.andReturn().getRequest().getSession(false);
    }

    static String conteudo(ResultActions resultado) throws Exception {
        MvcResult resposta = resultado.andReturn();
        return resposta.getResponse().getContentAsString();
    }

    static String extrair(String texto, String expressao) {
        Matcher achado = Pattern.compile(expressao).matcher(texto);
        assertThat(achado.find()).as("%s em:%n%s", expressao, texto).isTrue();
        return achado.group(1);
    }
}
