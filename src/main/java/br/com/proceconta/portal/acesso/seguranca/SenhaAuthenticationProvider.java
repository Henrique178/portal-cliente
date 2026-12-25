package br.com.proceconta.portal.acesso.seguranca;

import br.com.proceconta.portal.acesso.service.LoginService;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
class SenhaAuthenticationProvider implements AuthenticationProvider {

    private final LoginService login;

    SenhaAuthenticationProvider(LoginService login) {
        this.login = login;
    }

    @Override
    public Authentication authenticate(Authentication pedido) {
        return login.autenticarSenha(pedido.getName(), String.valueOf(pedido.getCredentials()))
                .map(usuario -> SessaoMfa.autenticar(usuario, false))
                .orElseThrow(() -> new BadCredentialsException("Acesso recusado"));
    }

    @Override
    public boolean supports(Class<?> tipo) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(tipo);
    }
}
