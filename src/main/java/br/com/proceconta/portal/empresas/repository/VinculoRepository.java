package br.com.proceconta.portal.empresas.repository;

import br.com.proceconta.portal.empresas.domain.Vinculo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VinculoRepository extends JpaRepository<Vinculo, Long> {

    @EntityGraph(attributePaths = {"usuario", "setoresLiberados"})
    @Query("select v from Vinculo v where v.empresa.id = :empresaId order by v.usuario.nome")
    List<Vinculo> daEmpresa(Long empresaId);

    Optional<Vinculo> findByIdAndEmpresaId(Long id, Long empresaId);

    @EntityGraph(attributePaths = "setoresLiberados")
    Optional<Vinculo> findByUsuarioIdAndEmpresaId(Long usuarioId, Long empresaId);
}
