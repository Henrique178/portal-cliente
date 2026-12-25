package br.com.proceconta.portal.acesso.seguranca;

import br.com.proceconta.portal.acesso.domain.UsuarioLogado;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** Diferencia a sessão que passou só pela senha da que concluiu também o segundo fator. */
final class SessaoMfa {

    private static final String FATOR_2FA = "FATOR_2FA";

    private SessaoMfa() {
    }

    static Authentication autenticar(UsuarioLogado usuario, boolean segundoFatorConfirmado) {
        List<GrantedAuthority> autoridades = new ArrayList<>();
        autoridades.add(new SimpleGrantedAuthority("ROLE_" + usuario.perfil().name()));
        if (segundoFatorConfirmado) {
            autoridades.add(new SimpleGrantedAuthority(FATOR_2FA));
        }
        return UsernamePasswordAuthenticationToken.authenticated(usuario, null, autoridades);
    }

    static boolean loginCompleto(Authentication autenticacao) {
        return autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioLogado usuario
                && (!usuario.mfaExigido() || segundoFatorConfirmado(autenticacao));
    }

    static boolean segundoFatorPendente(Authentication autenticacao) {
        return autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioLogado
                && !loginCompleto(autenticacao);
    }

    private static boolean segundoFatorConfirmado(Authentication autenticacao) {
        return autenticacao.getAuthorities().stream().anyMatch(a -> FATOR_2FA.equals(a.getAuthority()));
    }
}
