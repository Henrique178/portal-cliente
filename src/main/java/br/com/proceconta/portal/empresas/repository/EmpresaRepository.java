package br.com.proceconta.portal.empresas.repository;

import br.com.proceconta.portal.empresas.domain.Empresa;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EmpresaRepository extends JpaRepository<Empresa, Long> {

    /**
     * Regra de isolamento. O administrador vê tudo; os demais, só empresas ativas da sua carteira
     * (equipe) ou às quais estão vinculados (clientes). Toda consulta por empresa passa por aqui.
     */
    String VISIVEL = """
             (:administrador = true or (e.ativa = true and (
                 exists (select 1 from Carteira c where c.empresa = e and c.colaborador.id = :usuarioId)
                 or exists (select 1 from Vinculo v where v.empresa = e and v.usuario.id = :usuarioId))))
            """;

    @Query("select e from Empresa e where " + VISIVEL + " order by e.razaoSocial")
    List<Empresa> visiveis(Long usuarioId, boolean administrador);

    @EntityGraph(attributePaths = "setores")
    @Query("select e from Empresa e where e.id = :id and " + VISIVEL)
    Optional<Empresa> visivel(Long id, Long usuarioId, boolean administrador);

    boolean existsByCnpj(String cnpj);
}
