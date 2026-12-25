package br.com.proceconta.portal.acesso.seguranca;

import br.com.proceconta.portal.acesso.domain.UsuarioLogado;
import br.com.proceconta.portal.acesso.service.LoginService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

/** Derruba na hora sessões de contas desativadas ou que trocaram de senha ou de 2FA. */
class SessaoRevogadaFilter extends OncePerRequestFilter {

    private final LoginService login;

    SessaoRevogadaFilter(LoginService login) {
        this.login = login;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioLogado usuario
                && !login.sessaoValida(usuario)) {
            new SecurityContextLogoutHandler().logout(requisicao, resposta, autenticacao);
            resposta.sendRedirect(requisicao.getContextPath() + "/login?encerrada");
            return;
        }
        cadeia.doFilter(requisicao, resposta);
    }
}
