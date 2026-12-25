package br.com.proceconta.portal.acesso.service;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.acesso.domain.Usuario;
import br.com.proceconta.portal.acesso.repository.UsuarioRepository;
import br.com.proceconta.portal.auditoria.domain.Acao;
import br.com.proceconta.portal.auditoria.domain.NovoEvento;
import br.com.proceconta.portal.auditoria.service.AuditoriaService;
import br.com.proceconta.portal.comum.NaoEncontradoException;
import br.com.proceconta.portal.comum.RegraNegocioException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final SenhaService senhas;
    private final AuditoriaService auditoria;
    private final Clock relogio;

    public UsuarioService(UsuarioRepository usuarios, SenhaService senhas, AuditoriaService auditoria,
                          Clock relogio) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return usuarios.findAll(Sort.by("nome"));
    }

    @Transactional(readOnly = true)
    public List<Usuario> ativosComPerfil(Perfil perfil) {
        return usuarios.findByPerfilAndAtivoTrueOrderByNome(perfil);
    }

    @Transactional(readOnly = true)
    public Usuario buscar(Long id) {
        return usuarios.findById(id).orElseThrow(NaoEncontradoException::new);
    }

    @Transactional
    public Usuario criar(String nome, String email, Perfil perfil, Long autorId) {
        if (usuarios.existsByEmail(Usuario.normalizarEmail(email))) {
            throw new RegraNegocioException("Já existe um usuário com este e-mail.");
        }
        Usuario usuario = usuarios.saveAndFlush(new Usuario(nome, email, perfil, relogio.instant()));
        auditoria.registrar(NovoEvento.usuario(
                Acao.USUARIO_CRIADO, autorId, usuario.getId(), "Perfil: " + perfil.getDescricao()));
        senhas.convidar(usuario, autorId);
        return usuario;
    }

    @Transactional
    public void alterar(Long id, String nome, boolean ativo, Long autorId) {
        Usuario usuario = travar(id);
        if (!ativo) {
            impedirSobreSi(id, autorId);
        }
        List<String> mudancas = new ArrayList<>();
        if (!usuario.getNome().equals(nome.strip())) {
            mudancas.add("Nome alterado");
        }
        if (usuario.isAtivo() != ativo) {
            mudancas.add(ativo ? "Reativado" : "Desativado");
        }
        if (mudancas.isEmpty()) {
            return;
        }
        usuario.alterar(nome, ativo);
        auditoria.registrar(
                NovoEvento.usuario(Acao.USUARIO_ALTERADO, autorId, id, String.join("; ", mudancas)));
    }

    @Transactional
    public void reenviarConvite(Long id, Long autorId) {
        Usuario usuario = travar(id);
        if (!usuario.isConvitePendente() || !usuario.isAtivo()) {
            throw new RegraNegocioException("Este usuário não tem convite pendente.");
        }
        senhas.convidar(usuario, autorId);
    }

    /** Para quem perdeu o celular e os códigos de recuperação. O usuário cadastra outro app no próximo login. */
    @Transactional
    public void reiniciarMfa(Long id, Long autorId) {
        impedirSobreSi(id, autorId);
        travar(id).reiniciarMfa();
        auditoria.registrar(NovoEvento.usuario(Acao.MFA_REINICIADO, autorId, id, null));
    }

    private Usuario travar(Long id) {
        return usuarios.travarPorId(id).orElseThrow(NaoEncontradoException::new);
    }

    /** Garante que sempre sobra um administrador com acesso. */
    private static void impedirSobreSi(Long id, Long autorId) {
        if (id.equals(autorId)) {
            throw new RegraNegocioException("Você não pode fazer isso na sua própria conta.");
        }
    }
}
