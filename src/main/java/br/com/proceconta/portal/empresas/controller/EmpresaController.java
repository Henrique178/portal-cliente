package br.com.proceconta.portal.empresas.controller;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.acesso.domain.UsuarioLogado;
import br.com.proceconta.portal.acesso.service.UsuarioService;
import br.com.proceconta.portal.comum.RegraNegocioException;
import br.com.proceconta.portal.empresas.domain.Empresa;
import br.com.proceconta.portal.empresas.domain.Papel;
import br.com.proceconta.portal.empresas.domain.Regime;
import br.com.proceconta.portal.empresas.service.EmpresaService;
import jakarta.validation.Valid;
import java.util.Set;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/empresas")
class EmpresaController {

    private static final String SO_ADMINISTRADOR = "hasRole('ADMINISTRADOR')";

    private final EmpresaService empresas;
    private final UsuarioService usuarios;

    EmpresaController(EmpresaService empresas, UsuarioService usuarios) {
        this.empresas = empresas;
        this.usuarios = usuarios;
    }

    @GetMapping
    String listar(@AuthenticationPrincipal UsuarioLogado logado, Model model) {
        model.addAttribute("empresas", empresas.listar(logado));
        return "empresas/lista";
    }

    @GetMapping("/{id}")
    String detalhe(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado logado, Model model) {
        Empresa empresa = empresas.visualizar(id, logado);
        model.addAttribute("empresa", empresa);
        model.addAttribute("setores", empresas.setoresPermitidos(id, logado));
        if (logado.isAdministrador()) {
            model.addAttribute("carteira", empresas.carteira(id));
            model.addAttribute("vinculos", empresas.vinculos(id));
            model.addAttribute("colaboradores", usuarios.ativosComPerfil(Perfil.COLABORADOR));
            model.addAttribute("clientes", usuarios.ativosComPerfil(Perfil.CLIENTE));
            model.addAttribute("papeis", Papel.values());
        }
        return "empresas/detalhe";
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @GetMapping("/nova")
    String nova(Model model) {
        return formulario(null, new EmpresaForm(), model);
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @PostMapping
    String criar(@Valid @ModelAttribute("form") EmpresaForm form, BindingResult erros,
                 @AuthenticationPrincipal UsuarioLogado logado, Model model, RedirectAttributes redirect) {
        if (!erros.hasErrors()) {
            try {
                Long id = empresas.criar(form.dados(), logado);
                redirect.addFlashAttribute("sucesso", "Empresa cadastrada.");
                return "redirect:/empresas/" + id;
            } catch (RegraNegocioException e) {
                erros.rejectValue("cnpj", "regra", e.getMessage());
            }
        }
        return formulario(null, form, model);
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @GetMapping("/{id}/editar")
    String editar(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado logado, Model model) {
        return formulario(id, EmpresaForm.de(empresas.paraEditar(id, logado)), model);
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @PostMapping("/{id}")
    String alterar(@PathVariable Long id, @Valid @ModelAttribute("form") EmpresaForm form, BindingResult erros,
                   @AuthenticationPrincipal UsuarioLogado logado, Model model, RedirectAttributes redirect) {
        if (!erros.hasErrors()) {
            try {
                empresas.alterar(id, form.dados(), logado);
                redirect.addFlashAttribute("sucesso", "Alterações salvas.");
                return "redirect:/empresas/" + id;
            } catch (RegraNegocioException e) {
                erros.rejectValue("setorIds", "regra", e.getMessage());
            }
        }
        return formulario(id, form, model);
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @PostMapping("/{id}/carteira")
    String incluirNaCarteira(@PathVariable Long id, @RequestParam Long colaboradorId, @RequestParam Long setorId,
                             @AuthenticationPrincipal UsuarioLogado logado, RedirectAttributes redirect) {
        empresas.incluirNaCarteira(id, colaboradorId, setorId, logado);
        return voltar(id, "Colaborador incluído na carteira.", redirect);
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @PostMapping("/{id}/carteira/{carteiraId}/remocao")
    String removerDaCarteira(@PathVariable Long id, @PathVariable Long carteiraId,
                             @AuthenticationPrincipal UsuarioLogado logado, RedirectAttributes redirect) {
        empresas.removerDaCarteira(id, carteiraId, logado);
        return voltar(id, "Colaborador removido da carteira.", redirect);
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @PostMapping("/{id}/vinculos")
    String vincular(@PathVariable Long id, @RequestParam Long usuarioId, @RequestParam Papel papel,
                    @RequestParam(required = false) Set<Long> setorIds,
                    @AuthenticationPrincipal UsuarioLogado logado, RedirectAttributes redirect) {
        empresas.vincularCliente(id, usuarioId, papel, setorIds == null ? Set.of() : setorIds, logado);
        return voltar(id, "Cliente vinculado à empresa.", redirect);
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @PostMapping("/{id}/vinculos/{vinculoId}/remocao")
    String desvincular(@PathVariable Long id, @PathVariable Long vinculoId,
                       @AuthenticationPrincipal UsuarioLogado logado, RedirectAttributes redirect) {
        empresas.desvincularCliente(id, vinculoId, logado);
        return voltar(id, "Cliente desvinculado da empresa.", redirect);
    }

    private String formulario(Long id, EmpresaForm form, Model model) {
        model.addAttribute("id", id);
        model.addAttribute("form", form);
        model.addAttribute("regimes", Regime.values());
        model.addAttribute("todosSetores", empresas.todosSetores());
        return "empresas/formulario";
    }

    private static String voltar(Long id, String mensagem, RedirectAttributes redirect) {
        redirect.addFlashAttribute("sucesso", mensagem);
        return "redirect:/empresas/" + id;
    }
}
