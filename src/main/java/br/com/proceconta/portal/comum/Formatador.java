package br.com.proceconta.portal.comum;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** Usado nos templates como {@code @formatador}. */
@Component("formatador")
public class Formatador {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(FUSO);

    public String dataHora(Instant instante) {
        return instante == null ? "" : DATA_HORA.format(instante);
    }
}
