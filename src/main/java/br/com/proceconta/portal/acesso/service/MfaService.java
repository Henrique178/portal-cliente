package br.com.proceconta.portal.acesso.service;

import br.com.proceconta.portal.acesso.domain.CodigoRecuperacao;
import br.com.proceconta.portal.acesso.domain.Usuario;
import br.com.proceconta.portal.acesso.repository.CodigoRecuperacaoRepository;
import br.com.proceconta.portal.acesso.repository.UsuarioRepository;
import br.com.proceconta.portal.auditoria.domain.Acao;
import br.com.proceconta.portal.auditoria.domain.NovoEvento;
import br.com.proceconta.portal.auditoria.service.AuditoriaService;
import br.com.proceconta.portal.comum.CifradorService;
import br.com.proceconta.portal.comum.Hashes;
import br.com.proceconta.portal.comum.NaoEncontradoException;
import br.com.proceconta.portal.comum.RegraNegocioException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Segundo fator por app autenticador, com códigos de recuperação de uso único. */
@Service
public class MfaService {

    private static final String EMISSOR = "Portal do Cliente";
    private static final int QUANTIDADE_CODIGOS = 8;

    private final UsuarioRepository usuarios;
    private final CodigoRecuperacaoRepository codigos;
    private final CifradorService cifrador;
    private final LoginService login;
    private final AuditoriaService auditoria;
    private final Clock relogio;
    private final SecureRandom aleatorio = new SecureRandom();

    public MfaService(UsuarioRepository usuarios, CodigoRecuperacaoRepository codigos, CifradorService cifrador,
                      LoginService login, AuditoriaService auditoria, Clock relogio) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.cifrador = cifrador;
        this.login = login;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    public record Configuracao(String segredo, String qrCodeSvg) {
    }

    /** Segredo pendente do usuário. Recarregar a página mostra o mesmo, até ser confirmado. */
    @Transactional
    public Configuracao prepararConfiguracao(Long usuarioId) {
        Usuario usuario = travar(usuarioId);
        exigirInativo(usuario);
        if (usuario.getMfaSegredo() == null) {
            usuario.prepararMfa(cifrador.cifrar(Totp.novoSegredo()));
        }
        String segredo = cifrador.decifrar(usuario.getMfaSegredo());
        return new Configuracao(segredo, QrCode.svg(Totp.uri(EMISSOR, usuario.getEmail(), segredo)));
    }

    /** Ativa o 2FA se o código conferir e devolve os códigos de recuperação, que só aparecem desta vez. */
    @Transactional
    public Optional<List<String>> ativar(Long usuarioId, String codigo) {
        Usuario usuario = travar(usuarioId);
        exigirInativo(usuario);
        Instant agora = relogio.instant();
        if (usuario.getMfaSegredo() == null || usuario.isBloqueado(agora)) {
            return Optional.empty();
        }
        OptionalLong passo = validarTotp(usuario, limpar(codigo), agora);
        if (passo.isEmpty()) {
            login.registrarFalha(usuario, Acao.MFA_FALHA, agora);
            return Optional.empty();
        }
        usuario.ativarMfa(passo.getAsLong());
        List<String> novos = gerarCodigosRecuperacao(usuarioId);
        auditoria.registrar(NovoEvento.conta(Acao.MFA_ATIVADO, usuarioId));
        login.concluirLogin(usuario);
        return Optional.of(novos);
    }

    /** Confere o código do app ou um código de recuperação e conclui o login. */
    @Transactional
    public boolean confirmar(Long usuarioId, String codigo) {
        Usuario usuario = travar(usuarioId);
        Instant agora = relogio.instant();
        if (!usuario.isMfaAtivo() || !usuario.isAtivo()) {
            return false;
        }
        if (usuario.isBloqueado(agora)) {
            auditoria.registrar(NovoEvento.conta(Acao.MFA_FALHA, usuarioId));
            return false;
        }
        String limpo = limpar(codigo);
        OptionalLong passo = validarTotp(usuario, limpo, agora);
        if (passo.isPresent()) {
            usuario.registrarPassoMfa(passo.getAsLong());
        } else if (!usarCodigoRecuperacao(usuarioId, limpo, agora)) {
            login.registrarFalha(usuario, Acao.MFA_FALHA, agora);
            return false;
        }
        login.concluirLogin(usuario);
        return true;
    }

    private OptionalLong validarTotp(Usuario usuario, String codigo, Instant agora) {
        return Totp.validar(cifrador.decifrar(usuario.getMfaSegredo()), codigo, agora, usuario.getMfaUltimoPasso());
    }

    private boolean usarCodigoRecuperacao(Long usuarioId, String codigo, Instant agora) {
        Optional<CodigoRecuperacao> encontrado =
                codigos.findByUsuarioIdAndCodigoHashAndUsadoEmIsNull(usuarioId, Hashes.sha256(codigo));
        encontrado.ifPresent(c -> {
            c.usar(agora);
            auditoria.registrar(NovoEvento.conta(Acao.MFA_CODIGO_RECUPERACAO_USADO, usuarioId));
        });
        return encontrado.isPresent();
    }

    private List<String> gerarCodigosRecuperacao(Long usuarioId) {
        codigos.apagarDoUsuario(usuarioId);
        List<String> novos = new ArrayList<>();
        for (int i = 0; i < QUANTIDADE_CODIGOS; i++) {
            byte[] bytes = new byte[10];
            aleatorio.nextBytes(bytes);
            String codigo = Base32.codificar(bytes);
            codigos.save(new CodigoRecuperacao(usuarioId, Hashes.sha256(codigo)));
            novos.add(codigo.replaceAll("(.{4})(?=.)", "$1-"));
        }
        return novos;
    }

    private Usuario travar(Long usuarioId) {
        return usuarios.travarPorId(usuarioId).orElseThrow(NaoEncontradoException::new);
    }

    /** Sem isto, quem só tem a senha poderia trocar o app autenticador de outra pessoa. */
    private static void exigirInativo(Usuario usuario) {
        if (usuario.isMfaAtivo()) {
            throw new RegraNegocioException("O segundo fator já está ativo.");
        }
    }

    private static String limpar(String codigo) {
        return codigo.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }
}
