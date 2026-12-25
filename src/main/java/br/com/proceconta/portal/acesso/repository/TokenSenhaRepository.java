package br.com.proceconta.portal.acesso.repository;

import br.com.proceconta.portal.acesso.domain.TokenSenha;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TokenSenhaRepository extends JpaRepository<TokenSenha, Long> {

    Optional<TokenSenha> findByTokenHash(String tokenHash);

    boolean existsByUsuarioIdAndCriadoEmAfter(Long usuarioId, Instant instante);

    @Modifying
    @Query("update TokenSenha t set t.usadoEm = :agora where t.usuarioId = :usuarioId and t.usadoEm is null")
    void invalidarDoUsuario(Long usuarioId, Instant agora);

    /** Consome o link. Devolve zero se ele já foi usado ou expirou. */
    @Modifying
    @Query("update TokenSenha t set t.usadoEm = :agora "
            + "where t.tokenHash = :tokenHash and t.usadoEm is null and t.expiraEm > :agora")
    int usar(String tokenHash, Instant agora);
}
