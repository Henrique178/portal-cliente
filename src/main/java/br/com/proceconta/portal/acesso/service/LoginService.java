package br.com.proceconta.portal.acesso.service;

import br.com.proceconta.portal.acesso.domain.Usuario;
import br.com.proceconta.portal.acesso.domain.UsuarioLogado;
import br.com.proceconta.portal.acesso.repository.UsuarioRepository;
import br.com.proceconta.portal.auditoria.domain.Acao;
import br.com.proceconta.portal.auditoria.domain.NovoEvento;
import br.com.proceconta.portal.auditoria.service.AuditoriaService;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;
    private final AuditoriaService auditoria;
    private final Clock relogio;
    private final String hashFicticio;

    public LoginService(UsuarioRepository usuarios, PasswordEncoder codificador, AuditoriaService auditoria,
                        Clock relogio) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.auditoria = auditoria;
        this.relogio = relogio;
        this.hashFicticio = codificador.encode("senha-ficticia");
    }

    /** Confere e-mail e senha. Quem chama não deve revelar por que o acesso foi recusado. */
    @Transactional
    public Optional<UsuarioLogado> autenticarSenha(String email, String senha) {
        Instant agora = relogio.instant();
        Usuario usuario = usuarios.travarPorEmail(Usuario.normalizarEmail(email)).orElse(null);
        boolean podeTentar = usuario != null && usuario.isAtivo() && !usuario.isConvitePendente()
                && !usuario.isBloqueado(agora);
        // Sempre calcula um hash, para o tempo de resposta não revelar quais e-mails existem
        boolean confere = codificador.matches(senha, podeTentar ? usuario.getSenhaHash() : hashFicticio);

        if (!podeTentar) {
            auditoria.registrar(NovoEvento.conta(Acao.LOGIN_FALHA, usuario == null ? null : usuario.getId()));
            return Optional.empty();
        }
        if (!confere) {
            registrarFalha(usuario, Acao.LOGIN_FALHA, agora);
            return Optional.empty();
        }
        if (usuario.isMfaExigido()) {
            auditoria.registrar(NovoEvento.conta(Acao.LOGIN_AGUARDANDO_2FA, usuario.getId()));
        } else {
            concluirLogin(usuario);
        }
        return Optional.of(UsuarioLogado.de(usuario));
    }

    @Transactional
    public void registrarLogout(Long usuarioId) {
        auditoria.registrar(NovoEvento.conta(Acao.LOGOUT, usuarioId));
    }

    @Transactional(readOnly = true)
    public boolean sessaoValida(UsuarioLogado logado) {
        return usuarios.sessaoValida(logado.id(), logado.versaoCredencial());
    }

    void concluirLogin(Usuario usuario) {
        usuario.registrarLoginCompleto();
        auditoria.registrar(NovoEvento.conta(Acao.LOGIN, usuario.getId()));
    }

    void registrarFalha(Usuario usuario, Acao acao, Instant agora) {
        boolean bloqueou = usuario.registrarFalha(agora);
        auditoria.registrar(NovoEvento.conta(acao, usuario.getId()));
        if (bloqueou) {
            auditoria.registrar(NovoEvento.conta(Acao.CONTA_BLOQUEADA, usuario.getId()));
        }
    }
}
