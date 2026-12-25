package br.com.proceconta.portal.acesso.service;

import br.com.proceconta.portal.comum.PortalProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class EmailSenhaListener {

    private static final Logger log = LoggerFactory.getLogger(EmailSenhaListener.class);

    private final JavaMailSender correio;
    private final PortalProperties propriedades;

    EmailSenhaListener(JavaMailSender correio, PortalProperties propriedades) {
        this.correio = correio;
        this.propriedades = propriedades;
    }

    @Async
    @TransactionalEventListener
    public void enviar(EmailSenha pedido) {
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(propriedades.emailRemetente());
        mensagem.setTo(pedido.email());
        if (pedido.convite()) {
            mensagem.setSubject("Seu acesso ao Portal do Cliente");
            mensagem.setText("""
                    Olá, %s.

                    Você foi convidado para o Portal do Cliente. Crie sua senha neste link:
                    %s

                    O link vale por %d horas e só pode ser usado uma vez.
                    """.formatted(pedido.nome(), pedido.link(), SenhaService.VALIDADE_CONVITE.toHours()));
        } else {
            mensagem.setSubject("Redefinição de senha do Portal do Cliente");
            mensagem.setText("""
                    Olá, %s.

                    Recebemos um pedido para redefinir sua senha. Para continuar, use este link:
                    %s

                    O link vale por %d minutos e só pode ser usado uma vez.
                    Se não foi você, ignore este e-mail: sua senha continua a mesma.
                    """.formatted(pedido.nome(), pedido.link(), SenhaService.VALIDADE_REDEFINICAO.toMinutes()));
        }
        try {
            correio.send(mensagem);
        } catch (MailException e) {
            // A pessoa pode pedir um novo link em "Esqueci minha senha"
            log.error("Não foi possível enviar o e-mail de acesso", e);
        }
    }
}
