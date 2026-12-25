package br.com.proceconta.portal.empresas.repository;

import br.com.proceconta.portal.empresas.domain.Carteira;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CarteiraRepository extends JpaRepository<Carteira, Long> {

    @EntityGraph(attributePaths = {"colaborador", "setor"})
    @Query("select c from Carteira c where c.empresa.id = :empresaId order by c.setor.nome, c.colaborador.nome")
    List<Carteira> daEmpresa(Long empresaId);

    Optional<Carteira> findByIdAndEmpresaId(Long id, Long empresaId);

    boolean existsByColaboradorIdAndEmpresaIdAndSetorId(Long colaboradorId, Long empresaId, Long setorId);
}
