package br.com.proceconta.portal.acesso.controller;

import br.com.proceconta.portal.acesso.service.SenhaService;
import br.com.proceconta.portal.comum.RegraNegocioException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class AcessoController {

    private final SenhaService senhas;

    AcessoController(SenhaService senhas) {
        this.senhas = senhas;
    }

    @GetMapping("/")
    String inicio() {
        return "redirect:/empresas";
    }

    @GetMapping("/login")
    String login() {
        return "acesso/login";
    }

    @GetMapping("/esqueci-senha")
    String esqueciSenha() {
        return "acesso/esqueci-senha";
    }

    @PostMapping("/esqueci-senha")
    String pedirRedefinicao(@RequestParam String email, RedirectAttributes redirect) {
        senhas.pedirRedefinicao(email);
        redirect.addFlashAttribute("sucesso",
                "Se o e-mail estiver cadastrado, você receberá um link para criar uma nova senha.");
        return "redirect:/login";
    }

    @GetMapping("/senha")
    String novaSenha(@RequestParam String token, Model model) {
        model.addAttribute("token", token);
        model.addAttribute("valido", senhas.linkValido(token));
        return "acesso/senha";
    }

    @PostMapping("/senha")
    String definirSenha(@RequestParam String token, @RequestParam String senha, @RequestParam String confirmacao,
                        Model model, RedirectAttributes redirect) {
        try {
            if (!senha.equals(confirmacao)) {
                throw new RegraNegocioException("As duas senhas não são iguais.");
            }
            senhas.definirSenha(token, senha);
        } catch (RegraNegocioException e) {
            model.addAttribute("erro", e.getMessage());
            return novaSenha(token, model);
        }
        redirect.addFlashAttribute("sucesso", "Senha criada. Entre com seu e-mail e a nova senha.");
        return "redirect:/login";
    }
}
