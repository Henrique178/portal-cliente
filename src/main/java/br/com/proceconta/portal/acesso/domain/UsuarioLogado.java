package br.com.proceconta.portal.acesso.domain;

import java.io.Serializable;
import org.springframework.security.core.AuthenticatedPrincipal;

/** Identidade guardada na sessão. Não carrega senha nem segredo. */
public record UsuarioLogado(
        Long id, String nome, String email, Perfil perfil, boolean mfaExigido, boolean mfaAtivo, int versaoCredencial)
        implements AuthenticatedPrincipal, Serializable {

    public static UsuarioLogado de(Usuario usuario) {
        return new UsuarioLogado(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPerfil(),
                usuario.isMfaExigido(), usuario.isMfaAtivo(), usuario.getVersaoCredencial());
    }

    public boolean isAdministrador() {
        return perfil == Perfil.ADMINISTRADOR;
    }

    @Override
    public String getName() {
        return email;
    }
}
