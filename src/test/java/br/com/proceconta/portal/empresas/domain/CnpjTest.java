package br.com.proceconta.portal.empresas.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CnpjTest {

    @Test
    void aceitaNumericoEAlfanumerico() {
        assertThat(Cnpj.normalizar("11.222.333/0001-81")).contains("11222333000181");
        // Exemplo publicado pela Receita Federal para o formato alfanumérico
        assertThat(Cnpj.normalizar("12.abc.345/01de-35")).contains("12ABC34501DE35");
        assertThat(Cnpj.formatar("12ABC34501DE35")).isEqualTo("12.ABC.345/01DE-35");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "11.222.333/0001-82", "00000000000000", "1122233300018", "12ABC34501DE3A"})
    void recusaInvalidos(String cnpj) {
        assertThat(Cnpj.normalizar(cnpj)).isEmpty();
    }
}
