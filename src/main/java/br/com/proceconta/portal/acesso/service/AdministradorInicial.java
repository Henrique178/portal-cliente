package br.com.proceconta.portal.acesso.service;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.acesso.domain.Usuario;
import br.com.proceconta.portal.acesso.repository.UsuarioRepository;
import br.com.proceconta.portal.auditoria.domain.Acao;
import br.com.proceconta.portal.auditoria.domain.NovoEvento;
import br.com.proceconta.portal.auditoria.service.AuditoriaService;
import br.com.proceconta.portal.comum.PortalProperties;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Com o banco vazio, convida o primeiro administrador. Assim não existe senha padrão. */
@Component
class AdministradorInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdministradorInicial.class);

    private final UsuarioRepository usuarios;
    private final SenhaService senhas;
    private final AuditoriaService auditoria;
    private final PortalProperties propriedades;
    private final Clock relogio;

    AdministradorInicial(UsuarioRepository usuarios, SenhaService senhas, AuditoriaService auditoria,
                         PortalProperties propriedades, Clock relogio) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.auditoria = auditoria;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        if (usuarios.count() > 0) {
            return;
        }
        PortalProperties.AdminInicial admin = propriedades.adminInicial();
        if (admin.email().isBlank()) {
            log.warn("Nenhum usuário cadastrado. Defina PORTAL_ADMIN_EMAIL para convidar o primeiro administrador.");
            return;
        }
        Usuario usuario = usuarios.saveAndFlush(
                new Usuario(admin.nome(), admin.email(), Perfil.ADMINISTRADOR, relogio.instant()));
        auditoria.registrar(NovoEvento.usuario(
                Acao.USUARIO_CRIADO, null, usuario.getId(), "Administrador inicial"));
        senhas.convidar(usuario, null);
        log.info("Convite do primeiro administrador enviado.");
    }
}
