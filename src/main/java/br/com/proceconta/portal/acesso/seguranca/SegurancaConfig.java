package br.com.proceconta.portal.acesso.seguranca;

import br.com.proceconta.portal.acesso.domain.UsuarioLogado;
import br.com.proceconta.portal.acesso.service.LoginService;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

@Configuration
@EnableMethodSecurity
class SegurancaConfig {

    private static final String POLITICA_CONTEUDO =
            "default-src 'self'; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'";

    @Bean
    SecurityFilterChain filtros(HttpSecurity http, LoginService login, SecurityContextRepository contextos) {
        return http
                .authorizeHttpRequests(regras -> regras
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers("/css/**", "/login", "/esqueci-senha", "/senha").permitAll()
                        .requestMatchers("/2fa/**").authenticated()
                        // Todo o resto exige login completo; os perfis são conferidos em cada serviço
                        .anyRequest().access((autenticacao, contexto) ->
                                new AuthorizationDecision(SessaoMfa.loginCompleto(autenticacao.get()))))
                .formLogin(form -> form
                        .loginPage("/login")
                        .usernameParameter("email")
                        .passwordParameter("senha")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login?erro"))
                .logout(logout -> logout
                        .logoutUrl("/sair")
                        .addLogoutHandler((requisicao, resposta, autenticacao) -> {
                            if (autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioLogado usuario) {
                                login.registrarLogout(usuario.id());
                            }
                        })
                        .logoutSuccessUrl("/login?saiu"))
                .exceptionHandling(erros -> erros.accessDeniedHandler(segundoFatorOuNegado()))
                .securityContext(contexto -> contexto.securityContextRepository(contextos))
                .headers(cabecalhos -> cabecalhos
                        .contentSecurityPolicy(csp -> csp.policyDirectives(POLITICA_CONTEUDO))
                        // Os links de senha levam o token na URL, que não pode vazar para outros sites
                        .referrerPolicy(politica -> politica.policy(ReferrerPolicy.SAME_ORIGIN)))
                .addFilterBefore(new SessaoRevogadaFilter(login), AuthorizationFilter.class)
                .build();
    }

    @Bean
    SecurityContextRepository contextos() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    PasswordEncoder codificadorSenha() {
        return new BCryptPasswordEncoder(12);
    }

    private static AccessDeniedHandler segundoFatorOuNegado() {
        AccessDeniedHandler negado = new AccessDeniedHandlerImpl();
        return (requisicao, resposta, excecao) -> {
            if (SessaoMfa.segundoFatorPendente(SecurityContextHolder.getContext().getAuthentication())) {
                resposta.sendRedirect(requisicao.getContextPath() + "/2fa");
            } else {
                negado.handle(requisicao, resposta, excecao);
            }
        };
    }
}
