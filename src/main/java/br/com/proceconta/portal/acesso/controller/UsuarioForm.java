package br.com.proceconta.portal.acesso.controller;

import br.com.proceconta.portal.acesso.domain.Perfil;
import br.com.proceconta.portal.acesso.domain.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Na edição, e-mail e perfil são só exibidos. */
public class UsuarioForm {

    @NotBlank(message = "Informe o nome")
    @Size(max = 120, message = "Use até 120 caracteres")
    private String nome;
    @NotBlank(message = "Informe o e-mail")
    @Email(message = "E-mail inválido")
    @Size(max = 254, message = "Use até 254 caracteres")
    private String email;
    @NotNull(message = "Escolha o perfil")
    private Perfil perfil;
    private boolean ativo = true;

    static UsuarioForm de(Usuario usuario) {
        UsuarioForm form = new UsuarioForm();
        form.nome = usuario.getNome();
        form.email = usuario.getEmail();
        form.perfil = usuario.getPerfil();
        form.ativo = usuario.isAtivo();
        return form;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public void setPerfil(Perfil perfil) {
        this.perfil = perfil;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }
}
