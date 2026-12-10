package com.quadrosolicitacoes.usuario.dto;

import com.quadrosolicitacoes.usuario.Papel;
import com.quadrosolicitacoes.core.web.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UsuarioCreateRequest(
        @NotBlank(message = "Informe o nome") @Size(max = 255) String nome,
        @NotBlank(message = "Informe o e-mail") @Email(message = "Informe um e-mail válido") @Size(max = 255) String email,
        @NotBlank(message = "Informe a senha")
        @StrongPassword(uppercase = 1, lowercase = 1, digits = 1, special = 1) String senha,
        @NotNull(message = "Selecione o papel") Papel papel) {
}
