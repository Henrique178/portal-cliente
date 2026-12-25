package br.com.proceconta.portal.empresas.controller;

import br.com.proceconta.portal.empresas.domain.Empresa;
import br.com.proceconta.portal.empresas.domain.Regime;
import br.com.proceconta.portal.empresas.domain.Setor;
import br.com.proceconta.portal.empresas.service.EmpresaService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Na edição, o CNPJ é só exibido. */
public class EmpresaForm {

    private String cnpj;
    @NotBlank(message = "Informe a razão social")
    @Size(max = 200, message = "Use até 200 caracteres")
    private String razaoSocial;
    @NotNull(message = "Escolha o regime tributário")
    private Regime regime;
    private boolean ativa = true;
    @NotEmpty(message = "Escolha ao menos um setor")
    private Set<Long> setorIds = new HashSet<>();

    static EmpresaForm de(Empresa empresa) {
        EmpresaForm form = new EmpresaForm();
        form.cnpj = empresa.getCnpjFormatado();
        form.razaoSocial = empresa.getRazaoSocial();
        form.regime = empresa.getRegime();
        form.ativa = empresa.isAtiva();
        form.setorIds = empresa.getSetores().stream().map(Setor::getId).collect(Collectors.toSet());
        return form;
    }

    EmpresaService.Dados dados() {
        return new EmpresaService.Dados(cnpj, razaoSocial, regime, ativa, setorIds);
    }

    public String getCnpj() {
        return cnpj;
    }

    public void setCnpj(String cnpj) {
        this.cnpj = cnpj;
    }

    public String getRazaoSocial() {
        return razaoSocial;
    }

    public void setRazaoSocial(String razaoSocial) {
        this.razaoSocial = razaoSocial;
    }

    public Regime getRegime() {
        return regime;
    }

    public void setRegime(Regime regime) {
        this.regime = regime;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public void setAtiva(boolean ativa) {
        this.ativa = ativa;
    }

    public Set<Long> getSetorIds() {
        return setorIds;
    }

    public void setSetorIds(Set<Long> setorIds) {
        this.setorIds = setorIds;
    }
}
