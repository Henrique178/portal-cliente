package br.com.proceconta.portal.acesso.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public class TotpTest {

    private static final String SEGREDO =
            Base32.codificar("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    /** Vetores do apêndice B da RFC 6238, com os seis últimos dígitos. */
    @ParameterizedTest
    @CsvSource({"59,287082", "1111111109,081804", "1234567890,005924", "20000000000,353130"})
    void geraOsCodigosDaRfc(long segundos, String esperado) {
        assertThat(Totp.codigo(SEGREDO, Totp.passo(Instant.ofEpochSecond(segundos)))).isEqualTo(esperado);
    }

    @Test
    void codigoValeUmaVezEToleraUmPasso() {
        Instant agora = Instant.ofEpochSecond(1_234_567_890);
        long passo = Totp.passo(agora);
        String codigo = Totp.codigo(SEGREDO, passo);

        assertThat(Totp.validar(SEGREDO, codigo, agora.plusSeconds(30), 0)).hasValue(passo);
        assertThat(Totp.validar(SEGREDO, codigo, agora.plusSeconds(90), 0)).isEmpty();
        assertThat(Totp.validar(SEGREDO, codigo, agora, passo)).isEmpty();
    }

    /** Dá acesso ao gerador para os testes de integração. */
    public static String codigoPara(String segredo, Instant instante) {
        return Totp.codigo(segredo, Totp.passo(instante));
    }
}
