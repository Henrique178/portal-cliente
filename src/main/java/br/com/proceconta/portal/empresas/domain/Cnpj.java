package br.com.proceconta.portal.empresas.domain;

import java.util.Locale;
import java.util.Optional;

/** CNPJ numérico ou alfanumérico, formato emitido pela Receita Federal desde julho de 2026. */
public final class Cnpj {

    private Cnpj() {
    }

    /** Devolve os 14 caracteres sem pontuação, ou vazio se o CNPJ for inválido. */
    public static Optional<String> normalizar(String texto) {
        if (texto == null) {
            return Optional.empty();
        }
        String cnpj = texto.replaceAll("[./\\s-]", "").toUpperCase(Locale.ROOT);
        if (!cnpj.matches("[0-9A-Z]{12}[0-9]{2}") || cnpj.chars().distinct().count() == 1) {
            return Optional.empty();
        }
        boolean valido = digito(cnpj, 12) == cnpj.charAt(12) - '0' && digito(cnpj, 13) == cnpj.charAt(13) - '0';
        return valido ? Optional.of(cnpj) : Optional.empty();
    }

    public static String formatar(String cnpj) {
        return cnpj.substring(0, 2) + "." + cnpj.substring(2, 5) + "." + cnpj.substring(5, 8)
                + "/" + cnpj.substring(8, 12) + "-" + cnpj.substring(12);
    }

    /** Módulo 11 com pesos de 2 a 9 da direita para a esquerda; cada letra vale seu código ASCII menos 48. */
    private static int digito(String cnpj, int tamanho) {
        int soma = 0;
        int peso = 2;
        for (int i = tamanho - 1; i >= 0; i--) {
            soma += (cnpj.charAt(i) - '0') * peso;
            peso = peso == 9 ? 2 : peso + 1;
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
