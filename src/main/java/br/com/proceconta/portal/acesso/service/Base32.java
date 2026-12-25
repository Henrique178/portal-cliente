package br.com.proceconta.portal.acesso.service;

/** Base32 (RFC 4648, sem preenchimento), o formato que os apps autenticadores esperam. */
final class Base32 {

    private static final String ALFABETO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private Base32() {
    }

    static String codificar(byte[] dados) {
        StringBuilder texto = new StringBuilder();
        int acumulado = 0;
        int bits = 0;
        for (byte b : dados) {
            acumulado = (acumulado << 8) | (b & 0xFF);
            bits += 8;
            while (bits >= 5) {
                bits -= 5;
                texto.append(ALFABETO.charAt((acumulado >> bits) & 31));
            }
        }
        if (bits > 0) {
            texto.append(ALFABETO.charAt((acumulado << (5 - bits)) & 31));
        }
        return texto.toString();
    }

    static byte[] decodificar(String texto) {
        byte[] dados = new byte[texto.length() * 5 / 8];
        int acumulado = 0;
        int bits = 0;
        int posicao = 0;
        for (char c : texto.toCharArray()) {
            int valor = ALFABETO.indexOf(c);
            if (valor < 0) {
                throw new IllegalArgumentException("Base32 inválido");
            }
            acumulado = (acumulado << 5) | valor;
            bits += 5;
            if (bits >= 8) {
                bits -= 8;
                dados[posicao++] = (byte) (acumulado >> bits);
            }
        }
        return dados;
    }
}
