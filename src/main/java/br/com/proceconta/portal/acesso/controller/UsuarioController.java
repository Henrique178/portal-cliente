package br.com.proceconta.portal.acesso.controller;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.acesso.domain.UsuarioLogado;
import br.com.proceconta.portal.acesso.service.UsuarioService;
import br.com.proceconta.portal.comum.RegraNegocioException;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/usuarios")
@PreAuthorize("hasRole('ADMINISTRADOR')")
class UsuarioController {

    private final UsuarioService usuarios;

    UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @ModelAttribute("perfis")
    Perfil[] perfis() {
        return Perfil.values();
    }

    @GetMapping
    String listar(Model model) {
        model.addAttribute("usuarios", usuarios.listar());
        return "usuarios/lista";
    }

    @GetMapping("/novo")
    String novo(Model model) {
        model.addAttribute("form", new UsuarioForm());
        return "usuarios/novo";
    }

    @PostMapping
    String criar(@Valid @ModelAttribute("form") UsuarioForm form, BindingResult erros,
                 @AuthenticationPrincipal UsuarioLogado logado, RedirectAttributes redirect) {
        if (!erros.hasErrors()) {
            try {
                usuarios.criar(form.getNome(), form.getEmail(), form.getPerfil(), logado.id());
                redirect.addFlashAttribute("sucesso", "Usuário criado. O convite foi enviado por e-mail.");
                return "redirect:/usuarios";
            } catch (RegraNegocioException e) {
                erros.rejectValue("email", "regra", e.getMessage());
            }
        }
        return "usuarios/novo";
    }

    @GetMapping("/{id}")
    String editar(@PathVariable Long id, Model model) {
        var usuario = usuarios.buscar(id);
        model.addAttribute("usuario", usuario);
        model.addAttribute("form", UsuarioForm.de(usuario));
        return "usuarios/editar";
    }

    @PostMapping("/{id}")
    String alterar(@PathVariable Long id, @ModelAttribute("form") UsuarioForm form, BindingResult erros,
                   @AuthenticationPrincipal UsuarioLogado logado, Model model, RedirectAttributes redirect) {
        String nome = form.getNome() == null ? "" : form.getNome().strip();
        if (nome.isEmpty() || nome.length() > 120) {
            erros.rejectValue("nome", "tamanho", "Informe o nome, com até 120 caracteres");
            model.addAttribute("usuario", usuarios.buscar(id));
            return "usuarios/editar";
        }
        usuarios.alterar(id, nome, form.isAtivo(), logado.id());
        redirect.addFlashAttribute("sucesso", "Alterações salvas.");
        return "redirect:/usuarios/" + id;
    }

    @PostMapping("/{id}/convite")
    String reenviarConvite(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado logado,
                           RedirectAttributes redirect) {
        usuarios.reenviarConvite(id, logado.id());
        redirect.addFlashAttribute("sucesso", "Convite reenviado.");
        return "redirect:/usuarios/" + id;
    }

    @PostMapping("/{id}/2fa/reinicio")
    String reiniciarMfa(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado logado,
                        RedirectAttributes redirect) {
        usuarios.reiniciarMfa(id, logado.id());
        redirect.addFlashAttribute("sucesso",
                "Segundo fator reiniciado. O usuário vai cadastrar o app de novo no próximo login.");
        return "redirect:/usuarios/" + id;
    }
}
