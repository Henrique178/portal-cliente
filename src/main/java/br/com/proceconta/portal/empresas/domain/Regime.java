package br.com.proceconta.portal.empresas.domain;

public enum Regime {
    SIMPLES_NACIONAL("Simples Nacional"),
    MEI("MEI"),
    LUCRO_PRESUMIDO("Lucro Presumido"),
    LUCRO_REAL("Lucro Real"),
    IMUNE_ISENTA("Imune ou isenta");

    private final String descricao;

    Regime(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
