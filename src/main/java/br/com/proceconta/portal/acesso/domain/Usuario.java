package br.com.proceconta.portal.acesso.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Entity
public class Usuario {

    static final int MAXIMO_FALHAS = 5;
    static final Duration DURACAO_BLOQUEIO = Duration.ofMinutes(15);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nome;
    private String email;
    private String senhaHash;
    @Enumerated(EnumType.STRING)
    private Perfil perfil;
    private boolean ativo = true;
    private boolean mfaAtivo;
    private String mfaSegredo;
    private long mfaUltimoPasso;
    private int falhasLogin;
    private Instant bloqueadoAte;
    private int versaoCredencial;
    private Instant criadoEm;

    protected Usuario() {
    }

    public Usuario(String nome, String email, Perfil perfil, Instant criadoEm) {
        this.nome = nome.strip();
        this.email = normalizarEmail(email);
        this.perfil = perfil;
        this.criadoEm = criadoEm;
    }

    public static String normalizarEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public boolean isBloqueado(Instant agora) {
        return bloqueadoAte != null && agora.isBefore(bloqueadoAte);
    }

    /** Conta senha e segundo fator juntos. Devolve verdadeiro se esta falha bloqueou o acesso. */
    public boolean registrarFalha(Instant agora) {
        falhasLogin++;
        if (falhasLogin < MAXIMO_FALHAS) {
            return false;
        }
        falhasLogin = 0;
        bloqueadoAte = agora.plus(DURACAO_BLOQUEIO);
        return true;
    }

    /** Só depois do login completo: zerar após a senha permitiria tentar códigos de 2FA sem limite. */
    public void registrarLoginCompleto() {
        falhasLogin = 0;
        bloqueadoAte = null;
    }

    public void definirSenha(String novoHash) {
        senhaHash = novoHash;
        encerrarSessoes();
    }

    public void prepararMfa(String segredoCifrado) {
        if (mfaAtivo) {
            throw new IllegalStateException("Segundo fator já está ativo");
        }
        mfaSegredo = segredoCifrado;
    }

    public void ativarMfa(long passoUsado) {
        mfaAtivo = true;
        mfaUltimoPasso = passoUsado;
    }

    /** Cada código do app vale uma única vez. */
    public void registrarPassoMfa(long passoUsado) {
        mfaUltimoPasso = passoUsado;
    }

    public void reiniciarMfa() {
        mfaAtivo = false;
        mfaSegredo = null;
        encerrarSessoes();
    }

    public void alterar(String novoNome, boolean novoAtivo) {
        nome = novoNome.strip();
        if (ativo && !novoAtivo) {
            encerrarSessoes();
        }
        ativo = novoAtivo;
    }

    private void encerrarSessoes() {
        versaoCredencial++;
    }

    public boolean isMfaExigido() {
        return perfil.isEquipe() || mfaAtivo;
    }

    public boolean isConvitePendente() {
        return senhaHash == null;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public boolean isMfaAtivo() {
        return mfaAtivo;
    }

    public String getMfaSegredo() {
        return mfaSegredo;
    }

    public long getMfaUltimoPasso() {
        return mfaUltimoPasso;
    }

    public int getVersaoCredencial() {
        return versaoCredencial;
    }
}
