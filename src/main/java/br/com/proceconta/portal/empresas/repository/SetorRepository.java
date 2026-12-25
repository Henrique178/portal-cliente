package br.com.proceconta.portal.empresas.repository;

import br.com.proceconta.portal.empresas.domain.Setor;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SetorRepository extends JpaRepository<Setor, Long> {

    List<Setor> findAllByOrderByNome();
}
