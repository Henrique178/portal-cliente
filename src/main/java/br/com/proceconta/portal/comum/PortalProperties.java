package br.com.proceconta.portal.comum;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("portal")
public record PortalProperties(
        @NotBlank String urlBase,
        @NotBlank String chaveCriptografia,
        @NotBlank String emailRemetente,
        @NotNull @Valid @DefaultValue AdminInicial adminInicial) {

    public record AdminInicial(@DefaultValue("Administrador") String nome, @DefaultValue("") String email) {
    }
}
