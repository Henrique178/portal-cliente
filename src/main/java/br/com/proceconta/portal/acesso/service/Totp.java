package br.com.proceconta.portal.acesso.service;

import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Código de seis dígitos a cada 30 segundos (RFC 6238, HMAC-SHA1), compatível com os apps comuns. */
final class Totp {

    private static final int SEGUNDOS_PASSO = 30;
    /** Aceita um passo de diferença para tolerar relógio adiantado ou atrasado. */
    private static final int TOLERANCIA = 1;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Totp() {
    }

    static String novoSegredo() {
        byte[] bytes = new byte[20];
        ALEATORIO.nextBytes(bytes);
        return Base32.codificar(bytes);
    }

    /** Passo de tempo em que o código é válido, se for posterior ao último já usado. */
    static OptionalLong validar(String segredo, String codigo, Instant agora, long ultimoPasso) {
        long atual = passo(agora);
        for (long passo = atual - TOLERANCIA; passo <= atual + TOLERANCIA; passo++) {
            boolean confere = MessageDigest.isEqual(
                    codigo(segredo, passo).getBytes(StandardCharsets.UTF_8), codigo.getBytes(StandardCharsets.UTF_8));
            if (confere && passo > ultimoPasso) {
                return OptionalLong.of(passo);
            }
        }
        return OptionalLong.empty();
    }

    static long passo(Instant instante) {
        return Math.floorDiv(instante.getEpochSecond(), SEGUNDOS_PASSO);
    }

    static String codigo(String segredo, long passo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(Base32.decodificar(segredo), "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(passo).array());
            int inicio = hash[hash.length - 1] & 0x0F;
            int numero = ByteBuffer.wrap(hash, inicio, Integer.BYTES).getInt() & 0x7FFFFFFF;
            return "%06d".formatted(numero % 1_000_000);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    static String uri(String emissor, String conta, String segredo) {
        return "otpauth://totp/" + codificar(emissor) + ":" + codificar(conta)
                + "?secret=" + segredo + "&issuer=" + codificar(emissor) + "&algorithm=SHA1&digits=6&period=30";
    }

    private static String codificar(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
