package br.com.proceconta.portal.comum;

import br.com.proceconta.portal.acesso.domain.UsuarioLogado;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Comportamento comum das telas: usuário logado no modelo e aviso quando uma regra recusa a ação. */
@ControllerAdvice
class TelasAdvice {

    @ModelAttribute("logado")
    UsuarioLogado logado(@AuthenticationPrincipal UsuarioLogado logado) {
        return logado;
    }

    /** Volta para a tela de onde o formulário foi enviado e mostra a mensagem. */
    @ExceptionHandler(RegraNegocioException.class)
    String regraNegocio(RegraNegocioException erro, HttpServletRequest requisicao, RedirectAttributes redirect) {
        redirect.addFlashAttribute("erro", erro.getMessage());
        return "redirect:" + caminhoDeOrigem(requisicao);
    }

    /** Só o caminho, nunca o endereço completo, para não redirecionar para fora do portal. */
    private static String caminhoDeOrigem(HttpServletRequest requisicao) {
        String origem = requisicao.getHeader("Referer");
        try {
            String caminho = origem == null ? null : URI.create(origem).getPath();
            return caminho == null || !caminho.startsWith("/") || caminho.startsWith("//") ? "/" : caminho;
        } catch (IllegalArgumentException e) {
            return "/";
        }
    }
}
