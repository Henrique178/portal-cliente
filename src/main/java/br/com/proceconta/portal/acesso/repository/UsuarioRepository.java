package br.com.proceconta.portal.acesso.repository;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.acesso.domain.Usuario;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    boolean existsByEmail(String email);

    List<Usuario> findByPerfilAndAtivoTrueOrderByNome(Perfil perfil);

    /** Trava a linha para que tentativas simultâneas não escapem do limite de falhas. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.email = :email")
    Optional<Usuario> travarPorEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> travarPorId(Long id);

    @Query("select count(u) > 0 from Usuario u where u.id = :id and u.ativo = true and u.versaoCredencial = :versao")
    boolean sessaoValida(Long id, int versao);
}
