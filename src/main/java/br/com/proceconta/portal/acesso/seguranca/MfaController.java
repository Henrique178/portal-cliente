package br.com.proceconta.portal.acesso.seguranca;

import br.com.proceconta.portal.acesso.domain.UsuarioLogado;
import br.com.proceconta.portal.acesso.repository.UsuarioRepository;
import br.com.proceconta.portal.acesso.service.MfaService;
import br.com.proceconta.portal.comum.NaoEncontradoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Optional;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Etapa do segundo fator. Fica junto da segurança porque é ela que promove a sessão. */
@Controller
@RequestMapping("/2fa")
class MfaController {

    private static final String CODIGO_INVALIDO =
            "Código inválido ou já usado. Depois de 5 erros, o acesso fica bloqueado por 15 minutos.";

    private final MfaService mfa;
    private final UsuarioRepository usuarios;
    private final SecurityContextRepository contextos;

    MfaController(MfaService mfa, UsuarioRepository usuarios, SecurityContextRepository contextos) {
        this.mfa = mfa;
        this.usuarios = usuarios;
        this.contextos = contextos;
    }

    @GetMapping
    String pedirCodigo(@AuthenticationPrincipal UsuarioLogado logado) {
        if (loginCompleto()) {
            return "redirect:/";
        }
        return logado.mfaAtivo() ? "acesso/2fa" : "redirect:/2fa/configurar";
    }

    @PostMapping
    String confirmar(@RequestParam String codigo, @AuthenticationPrincipal UsuarioLogado logado, Model model,
                     HttpServletRequest requisicao, HttpServletResponse resposta) {
        if (!mfa.confirmar(logado.id(), codigo)) {
            model.addAttribute("erro", CODIGO_INVALIDO);
            return "acesso/2fa";
        }
        promoverSessao(logado, requisicao, resposta);
        return "redirect:/";
    }

    @GetMapping("/configurar")
    String configurar(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        if (logado.mfaAtivo()) {
            return "redirect:/2fa";
        }
        model.addAttribute("configuracao", mfa.prepararConfiguracao(logado.id()));
        return "acesso/2fa-configurar";
    }

    @PostMapping("/configurar")
    String ativar(@RequestParam String codigo, @AuthenticationPrincipal UsuarioLogado logado, Model model,
                  HttpServletRequest requisicao, HttpServletResponse resposta) {
        Optional<List<String>> codigos = mfa.ativar(logado.id(), codigo);
        if (codigos.isEmpty()) {
            model.addAttribute("erro", CODIGO_INVALIDO);
            return configurar(logado, model);
        }
        promoverSessao(logado, requisicao, resposta);
        model.addAttribute("codigos", codigos.get());
        return "acesso/2fa-codigos";
    }

    private void promoverSessao(UsuarioLogado logado, HttpServletRequest requisicao, HttpServletResponse resposta) {
        UsuarioLogado atualizado = usuarios.findById(logado.id()).map(UsuarioLogado::de)
                .orElseThrow(NaoEncontradoException::new);
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(SessaoMfa.autenticar(atualizado, true));
        SecurityContextHolder.setContext(contexto);
        requisicao.changeSessionId();
        contextos.saveContext(contexto, requisicao, resposta);
    }

    private static boolean loginCompleto() {
        return SessaoMfa.loginCompleto(SecurityContextHolder.getContext().getAuthentication());
    }
}
