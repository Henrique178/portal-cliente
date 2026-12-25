package br.com.proceconta.portal.acesso.service;

import br.com.proceconta.portal.acesso.domain.TokenSenha;
import br.com.proceconta.portal.acesso.domain.Usuario;
import br.com.proceconta.portal.acesso.repository.TokenSenhaRepository;
import br.com.proceconta.portal.acesso.repository.UsuarioRepository;
import br.com.proceconta.portal.auditoria.domain.Acao;
import br.com.proceconta.portal.auditoria.domain.NovoEvento;
import br.com.proceconta.portal.auditoria.service.AuditoriaService;
import br.com.proceconta.portal.comum.Hashes;
import br.com.proceconta.portal.comum.PortalProperties;
import br.com.proceconta.portal.comum.RegraNegocioException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Convite e redefinição de senha por link de uso único. */
@Service
public class SenhaService {

    static final Duration VALIDADE_CONVITE = Duration.ofHours(72);
    static final Duration VALIDADE_REDEFINICAO = Duration.ofMinutes(30);
    /** Evita que alguém encha a caixa de entrada de outra pessoa. */
    private static final Duration INTERVALO_ENTRE_PEDIDOS = Duration.ofMinutes(2);
    private static final int MINIMO_CARACTERES = 12;
    private static final int MAXIMO_BYTES = 72; // limite do BCrypt

    private final TokenSenhaRepository tokens;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;
    private final AuditoriaService auditoria;
    private final ApplicationEventPublisher eventos;
    private final PortalProperties propriedades;
    private final Clock relogio;
    private final SecureRandom aleatorio = new SecureRandom();

    public SenhaService(TokenSenhaRepository tokens, UsuarioRepository usuarios, PasswordEncoder codificador,
                        AuditoriaService auditoria, ApplicationEventPublisher eventos,
                        PortalProperties propriedades, Clock relogio) {
        this.tokens = tokens;
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.auditoria = auditoria;
        this.eventos = eventos;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Transactional
    public void convidar(Usuario usuario, Long autorId) {
        enviarLink(usuario, VALIDADE_CONVITE, true);
        auditoria.registrar(NovoEvento.usuario(Acao.CONVITE_ENVIADO, autorId, usuario.getId(), null));
    }

    /** Não informa se o e-mail existe: a tela responde sempre a mesma coisa. */
    @Transactional
    public void pedirRedefinicao(String email) {
        Instant limite = relogio.instant().minus(INTERVALO_ENTRE_PEDIDOS);
        usuarios.travarPorEmail(Usuario.normalizarEmail(email))
                .filter(Usuario::isAtivo)
                .filter(u -> !tokens.existsByUsuarioIdAndCriadoEmAfter(u.getId(), limite))
                .ifPresent(u -> {
                    enviarLink(u, VALIDADE_REDEFINICAO, false);
                    auditoria.registrar(NovoEvento.conta(Acao.SENHA_REDEFINICAO_PEDIDA, u.getId()));
                });
    }

    @Transactional(readOnly = true)
    public boolean linkValido(String token) {
        return tokens.findByTokenHash(Hashes.sha256(token)).filter(t -> t.isValido(relogio.instant())).isPresent();
    }

    @Transactional
    public void definirSenha(String token, String senha) {
        validarForca(senha);
        Instant agora = relogio.instant();
        String hash = Hashes.sha256(token);
        Usuario usuario = tokens.findByTokenHash(hash)
                .flatMap(t -> usuarios.travarPorId(t.getUsuarioId()))
                .filter(Usuario::isAtivo)
                .orElseThrow(SenhaService::linkInvalido);
        // O uso é decidido no banco, com a linha do usuário travada: o link vale uma vez só
        if (tokens.usar(hash, agora) == 0) {
            throw linkInvalido();
        }
        tokens.invalidarDoUsuario(usuario.getId(), agora);
        usuario.definirSenha(codificador.encode(senha));
        auditoria.registrar(NovoEvento.conta(Acao.SENHA_DEFINIDA, usuario.getId()));
    }

    private void enviarLink(Usuario usuario, Duration validade, boolean convite) {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant agora = relogio.instant();
        tokens.invalidarDoUsuario(usuario.getId(), agora);
        tokens.save(new TokenSenha(usuario.getId(), Hashes.sha256(token), agora, validade));
        eventos.publishEvent(new EmailSenha(usuario.getNome(), usuario.getEmail(),
                propriedades.urlBase() + "/senha?token=" + token, convite));
    }

    private static void validarForca(String senha) {
        if (senha.length() < MINIMO_CARACTERES || senha.chars().noneMatch(Character::isLetter)
                || senha.chars().allMatch(Character::isLetter)) {
            throw new RegraNegocioException("A senha precisa ter pelo menos " + MINIMO_CARACTERES
                    + " caracteres, com letras e números ou símbolos.");
        }
        if (senha.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES) {
            throw new RegraNegocioException("A senha é longa demais.");
        }
    }

    private static RegraNegocioException linkInvalido() {
        return new RegraNegocioException("Este link não vale mais. Peça um novo em “Esqueci minha senha”.");
    }
}
