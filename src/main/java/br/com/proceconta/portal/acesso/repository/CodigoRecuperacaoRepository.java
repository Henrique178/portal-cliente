package br.com.proceconta.portal.acesso.repository;

import br.com.proceconta.portal.acesso.domain.CodigoRecuperacao;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CodigoRecuperacaoRepository extends JpaRepository<CodigoRecuperacao, Long> {

    Optional<CodigoRecuperacao> findByUsuarioIdAndCodigoHashAndUsadoEmIsNull(Long usuarioId, String codigoHash);

    @Modifying
    @Query("delete from CodigoRecuperacao c where c.usuarioId = :usuarioId")
    void apagarDoUsuario(Long usuarioId);
}
