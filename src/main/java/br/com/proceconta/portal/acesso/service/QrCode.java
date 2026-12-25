package br.com.proceconta.portal.acesso.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

/** QR code em SVG. Gerado aqui para que o segredo do 2FA nunca passe por um serviço externo. */
final class QrCode {

    private QrCode() {
    }

    static String svg(String conteudo) {
        BitMatrix matriz;
        try {
            matriz = new QRCodeWriter().encode(conteudo, BarcodeFormat.QR_CODE, 0, 0);
        } catch (WriterException e) {
            throw new IllegalStateException(e);
        }
        StringBuilder caminho = new StringBuilder();
        for (int y = 0; y < matriz.getHeight(); y++) {
            for (int x = 0; x < matriz.getWidth(); x++) {
                if (matriz.get(x, y)) {
                    caminho.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
                }
            }
        }
        return """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 %d %d" role="img" \
                aria-label="QR code para o app autenticador" shape-rendering="crispEdges">\
                <rect width="100%%" height="100%%" fill="#fff"/><path d="%s" fill="#000"/></svg>"""
                .formatted(matriz.getWidth(), matriz.getHeight(), caminho);
    }
}
