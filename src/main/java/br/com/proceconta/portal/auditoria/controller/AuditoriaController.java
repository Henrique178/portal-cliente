package br.com.proceconta.portal.auditoria.controller;

import br.com.proceconta.portal.acesso.domain.UsuarioLogado;
import br.com.proceconta.portal.acesso.repository.UsuarioRepository;
import br.com.proceconta.portal.auditoria.domain.EventoAuditoria;
import br.com.proceconta.portal.auditoria.domain.FiltroAuditoria;
import br.com.proceconta.portal.auditoria.service.AuditoriaService;
import br.com.proceconta.portal.empresas.repository.EmpresaRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/auditoria")
@PreAuthorize("hasRole('ADMINISTRADOR')")
class AuditoriaController {

    private final AuditoriaService auditoria;
    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;

    AuditoriaController(AuditoriaService auditoria, UsuarioRepository usuarios, EmpresaRepository empresas) {
        this.auditoria = auditoria;
        this.usuarios = usuarios;
        this.empresas = empresas;
    }

    @GetMapping
    String consultar(FiltroAuditoria filtro, @RequestParam(defaultValue = "0") int pagina,
                     @AuthenticationPrincipal UsuarioLogado logado, Model model) {
        int paginaValida = Math.max(pagina, 0);
        List<EventoAuditoria> eventos = auditoria.consultar(filtro, paginaValida);
        auditoria.registrarConsulta(logado.id());
        boolean temMais = eventos.size() > AuditoriaService.TAMANHO_PAGINA;
        model.addAttribute("eventos", temMais ? eventos.subList(0, AuditoriaService.TAMANHO_PAGINA) : eventos);
        model.addAttribute("temMais", temMais);
        model.addAttribute("pagina", paginaValida);
        model.addAttribute("filtro", filtro);
        model.addAttribute("usuarios", usuarios.findAll(Sort.by("nome")));
        model.addAttribute("empresas", empresas.findAll(Sort.by("razaoSocial")));
        return "auditoria/lista";
    }

    @PostMapping("/verificacao")
    String verificar(RedirectAttributes redirect) {
        auditoria.primeiraQuebra().ifPresentOrElse(
                id -> redirect.addFlashAttribute("erro",
                        "A trilha foi adulterada: o primeiro problema está no evento " + id + "."),
                () -> redirect.addFlashAttribute("sucesso", "Trilha íntegra: nenhum evento foi alterado."));
        return "redirect:/auditoria";
    }
}
