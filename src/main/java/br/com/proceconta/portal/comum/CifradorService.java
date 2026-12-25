package br.com.proceconta.portal.comum;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/** AES-256-GCM para segredos que precisam ser lidos de volta, como a semente do 2FA. */
@Service
public class CifradorService {

    private static final int TAMANHO_IV = 12;
    private static final int BITS_TAG = 128;

    private final SecretKey chave;
    private final SecureRandom aleatorio = new SecureRandom();

    public CifradorService(PortalProperties propriedades) {
        byte[] bytes = Base64.getDecoder().decode(propriedades.chaveCriptografia());
        if (bytes.length != 32) {
            throw new IllegalStateException("portal.chave-criptografia deve ter 32 bytes em Base64");
        }
        this.chave = new SecretKeySpec(bytes, "AES");
    }

    public String cifrar(String texto) {
        byte[] iv = new byte[TAMANHO_IV];
        aleatorio.nextBytes(iv);
        byte[] cifrado = executar(Cipher.ENCRYPT_MODE, iv, texto.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder()
                .encodeToString(ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array());
    }

    public String decifrar(String cifrado) {
        ByteBuffer dados = ByteBuffer.wrap(Base64.getDecoder().decode(cifrado));
        byte[] iv = new byte[TAMANHO_IV];
        dados.get(iv);
        byte[] conteudo = new byte[dados.remaining()];
        dados.get(conteudo);
        return new String(executar(Cipher.DECRYPT_MODE, iv, conteudo), StandardCharsets.UTF_8);
    }

    private byte[] executar(int modo, byte[] iv, byte[] entrada) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(modo, chave, new GCMParameterSpec(BITS_TAG, iv));
            return cipher.doFinal(entrada);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar ou decifrar um segredo", e);
        }
    }
}
