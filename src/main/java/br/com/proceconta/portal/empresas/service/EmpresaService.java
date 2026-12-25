package br.com.proceconta.portal.empresas.service;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.acesso.domain.Usuario;
import br.com.proceconta.portal.acesso.domain.UsuarioLogado;
import br.com.proceconta.portal.acesso.repository.UsuarioRepository;
import br.com.proceconta.portal.auditoria.domain.Acao;
import br.com.proceconta.portal.auditoria.domain.NovoEvento;
import br.com.proceconta.portal.auditoria.service.AuditoriaService;
import br.com.proceconta.portal.comum.NaoEncontradoException;
import br.com.proceconta.portal.comum.RegraNegocioException;
import br.com.proceconta.portal.empresas.domain.Carteira;
import br.com.proceconta.portal.empresas.domain.Cnpj;
import br.com.proceconta.portal.empresas.domain.Empresa;
import br.com.proceconta.portal.empresas.domain.Papel;
import br.com.proceconta.portal.empresas.domain.Regime;
import br.com.proceconta.portal.empresas.domain.Setor;
import br.com.proceconta.portal.empresas.domain.Vinculo;
import br.com.proceconta.portal.empresas.repository.CarteiraRepository;
import br.com.proceconta.portal.empresas.repository.EmpresaRepository;
import br.com.proceconta.portal.empresas.repository.SetorRepository;
import br.com.proceconta.portal.empresas.repository.VinculoRepository;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmpresaService {

    private static final String SO_ADMINISTRADOR = "hasRole('ADMINISTRADOR')";

    private final EmpresaRepository empresas;
    private final SetorRepository setores;
    private final CarteiraRepository carteiras;
    private final VinculoRepository vinculos;
    private final UsuarioRepository usuarios;
    private final AuditoriaService auditoria;
    private final Clock relogio;

    public EmpresaService(EmpresaRepository empresas, SetorRepository setores, CarteiraRepository carteiras,
                          VinculoRepository vinculos, UsuarioRepository usuarios, AuditoriaService auditoria,
                          Clock relogio) {
        this.empresas = empresas;
        this.setores = setores;
        this.carteiras = carteiras;
        this.vinculos = vinculos;
        this.usuarios = usuarios;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    public record Dados(String cnpj, String razaoSocial, Regime regime, boolean ativa, Set<Long> setorIds) {
    }

    @Transactional(readOnly = true)
    public List<Empresa> listar(UsuarioLogado logado) {
        return empresas.visiveis(logado.id(), logado.isAdministrador());
    }

    /** Busca para exibir, com registro na auditoria. Fora do alcance do usuário, responde como inexistente. */
    @Transactional
    public Empresa visualizar(Long id, UsuarioLogado logado) {
        Empresa empresa = buscar(id, logado);
        auditoria.registrar(NovoEvento.empresa(Acao.EMPRESA_VISUALIZADA, logado.id(), id, null));
        return empresa;
    }

    /** Setores da empresa que este usuário pode ver. */
    @Transactional(readOnly = true)
    public Set<Setor> setoresPermitidos(Long empresaId, UsuarioLogado logado) {
        Empresa empresa = buscar(empresaId, logado);
        Set<Long> permitidos = switch (logado.perfil()) {
            case ADMINISTRADOR -> ids(empresa.getSetores());
            case COLABORADOR -> carteiras.daEmpresa(empresaId).stream()
                    .filter(c -> c.getColaborador().getId().equals(logado.id()))
                    .map(c -> c.getSetor().getId())
                    .collect(Collectors.toSet());
            case CLIENTE -> vinculos.findByUsuarioIdAndEmpresaId(logado.id(), empresaId)
                    .map(v -> v.getPapel() == Papel.GESTOR ? ids(empresa.getSetores()) : ids(v.getSetoresLiberados()))
                    .orElse(Set.of());
        };
        Set<Setor> resultado = new LinkedHashSet<>(empresa.getSetores());
        resultado.removeIf(s -> !permitidos.contains(s.getId()));
        return resultado;
    }

    @Transactional(readOnly = true)
    public List<Setor> todosSetores() {
        return setores.findAllByOrderByNome();
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @Transactional(readOnly = true)
    public List<Carteira> carteira(Long empresaId) {
        return carteiras.daEmpresa(empresaId);
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @Transactional(readOnly = true)
    public List<Vinculo> vinculos(Long empresaId) {
        return vinculos.daEmpresa(empresaId);
    }

    /** Para edição, que não conta como visualização. */
    @PreAuthorize(SO_ADMINISTRADOR)
    @Transactional(readOnly = true)
    public Empresa paraEditar(Long id, UsuarioLogado logado) {
        return buscar(id, logado);
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @Transactional
    public Long criar(Dados dados, UsuarioLogado autor) {
        String cnpj = Cnpj.normalizar(dados.cnpj())
                .orElseThrow(() -> new RegraNegocioException("CNPJ inválido."));
        if (empresas.existsByCnpj(cnpj)) {
            throw new RegraNegocioException("Já existe uma empresa com este CNPJ.");
        }
        Empresa empresa = new Empresa(cnpj, relogio.instant());
        empresa.alterar(dados.razaoSocial(), dados.regime(), dados.ativa(), setores.findAllById(dados.setorIds()));
        empresas.saveAndFlush(empresa);
        auditoria.registrar(NovoEvento.empresa(Acao.EMPRESA_CRIADA, autor.id(), empresa.getId(), null));
        return empresa.getId();
    }

    /** O CNPJ identifica a empresa e não muda depois do cadastro. */
    @PreAuthorize(SO_ADMINISTRADOR)
    @Transactional
    public void alterar(Long id, Dados dados, UsuarioLogado autor) {
        Empresa empresa = buscar(id, autor);
        List<Setor> novosSetores = setores.findAllById(dados.setorIds());
        impedirRemocaoDeSetorEmUso(id, ids(novosSetores));

        List<String> mudancas = new ArrayList<>();
        comparar(mudancas, "Razão social", empresa.getRazaoSocial(), dados.razaoSocial().strip());
        comparar(mudancas, "Regime", empresa.getRegime().getDescricao(), dados.regime().getDescricao());
        comparar(mudancas, "Situação", situacao(empresa.isAtiva()), situacao(dados.ativa()));
        comparar(mudancas, "Setores", nomes(empresa.getSetores()), nomes(novosSetores));
        if (mudancas.isEmpty()) {
            return;
        }
        empresa.alterar(dados.razaoSocial(), dados.regime(), dados.ativa(), novosSetores);
        empresas.flush();
        auditoria.registrar(NovoEvento.empresa(
                Acao.EMPRESA_ALTERADA, autor.id(), id, String.join("; ", mudancas)));
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @Transactional
    public void incluirNaCarteira(Long empresaId, Long colaboradorId, Long setorId, UsuarioLogado autor) {
        Empresa empresa = buscar(empresaId, autor);
        Usuario colaborador = usuarioAtivo(colaboradorId, Perfil.COLABORADOR);
        Setor setor = setoresContratados(empresa, Set.of(setorId)).getFirst();
        if (carteiras.existsByColaboradorIdAndEmpresaIdAndSetorId(colaboradorId, empresaId, setorId)) {
            throw new RegraNegocioException("Este colaborador já atende a empresa neste setor.");
        }
        carteiras.saveAndFlush(new Carteira(colaborador, empresa, setor));
        auditoria.registrar(NovoEvento.empresa(Acao.CARTEIRA_INCLUIDA, autor.id(), empresaId,
                "Usuário " + colaboradorId + ", setor " + setor.getNome()));
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @Transactional
    public void removerDaCarteira(Long empresaId, Long carteiraId, UsuarioLogado autor) {
        Carteira carteira = carteiras.findByIdAndEmpresaId(carteiraId, empresaId)
                .orElseThrow(NaoEncontradoException::new);
        String detalhe = "Usuário " + carteira.getColaborador().getId() + ", setor " + carteira.getSetor().getNome();
        carteiras.delete(carteira);
        auditoria.registrar(NovoEvento.empresa(Acao.CARTEIRA_REMOVIDA, autor.id(), empresaId, detalhe));
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @Transactional
    public void vincularCliente(Long empresaId, Long usuarioId, Papel papel, Set<Long> setorIds,
                                UsuarioLogado autor) {
        Empresa empresa = buscar(empresaId, autor);
        Usuario cliente = usuarioAtivo(usuarioId, Perfil.CLIENTE);
        if (papel == Papel.USUARIO && setorIds.isEmpty()) {
            throw new RegraNegocioException("Escolha ao menos um setor para o usuário.");
        }
        if (vinculos.findByUsuarioIdAndEmpresaId(usuarioId, empresaId).isPresent()) {
            throw new RegraNegocioException("Este cliente já está vinculado à empresa.");
        }
        List<Setor> liberados = papel == Papel.GESTOR ? List.of() : setoresContratados(empresa, setorIds);
        vinculos.saveAndFlush(new Vinculo(cliente, empresa, papel, liberados));
        auditoria.registrar(NovoEvento.empresa(Acao.VINCULO_INCLUIDO, autor.id(), empresaId,
                "Usuário " + usuarioId + ", papel " + papel.getDescricao()
                        + (liberados.isEmpty() ? "" : ", setores " + nomes(liberados))));
    }

    @PreAuthorize(SO_ADMINISTRADOR)
    @Transactional
    public void desvincularCliente(Long empresaId, Long vinculoId, UsuarioLogado autor) {
        Vinculo vinculo = vinculos.findByIdAndEmpresaId(vinculoId, empresaId)
                .orElseThrow(NaoEncontradoException::new);
        Long usuarioId = vinculo.getUsuario().getId();
        vinculos.delete(vinculo);
        auditoria.registrar(NovoEvento.empresa(
                Acao.VINCULO_REMOVIDO, autor.id(), empresaId, "Usuário " + usuarioId));
    }

    private Empresa buscar(Long id, UsuarioLogado logado) {
        return empresas.visivel(id, logado.id(), logado.isAdministrador())
                .orElseThrow(NaoEncontradoException::new);
    }

    private Usuario usuarioAtivo(Long id, Perfil perfil) {
        return usuarios.findById(id)
                .filter(u -> u.isAtivo() && u.getPerfil() == perfil)
                .orElseThrow(() -> new RegraNegocioException("Usuário inválido para esta ação."));
    }

    private static List<Setor> setoresContratados(Empresa empresa, Set<Long> setorIds) {
        List<Setor> encontrados = empresa.getSetores().stream().filter(s -> setorIds.contains(s.getId())).toList();
        if (encontrados.size() != setorIds.size()) {
            throw new RegraNegocioException("A empresa não contratou este setor.");
        }
        return encontrados;
    }

    private void impedirRemocaoDeSetorEmUso(Long empresaId, Set<Long> novosIds) {
        Set<String> emUso = new HashSet<>();
        carteiras.daEmpresa(empresaId).stream().map(Carteira::getSetor)
                .filter(s -> !novosIds.contains(s.getId())).map(Setor::getNome).forEach(emUso::add);
        vinculos.daEmpresa(empresaId).stream().flatMap(v -> v.getSetoresLiberados().stream())
                .filter(s -> !novosIds.contains(s.getId())).map(Setor::getNome).forEach(emUso::add);
        if (!emUso.isEmpty()) {
            throw new RegraNegocioException("Antes de tirar um setor contratado, remova quem está ligado a ele: "
                    + emUso.stream().sorted().collect(Collectors.joining(", ")) + ".");
        }
    }

    private static void comparar(List<String> mudancas, String campo, String antes, String depois) {
        if (!antes.equals(depois)) {
            mudancas.add(campo + ": " + antes + " → " + depois);
        }
    }

    private static String situacao(boolean ativa) {
        return ativa ? "ativa" : "inativa";
    }

    private static String nomes(Collection<Setor> setores) {
        return setores.isEmpty() ? "nenhum"
                : setores.stream().map(Setor::getNome).sorted().collect(Collectors.joining(", "));
    }

    private static Set<Long> ids(Collection<Setor> setores) {
        return setores.stream().map(Setor::getId).collect(Collectors.toSet());
    }
}
