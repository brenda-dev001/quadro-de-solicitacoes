package com.quadrosolicitacoes.solicitacao.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitacaoJustificativaRequest(
        @NotBlank(message = "Informe a justificativa ou a informação necessária")
        @Size(max = 5000, message = "Use até 5000 caracteres") String justificativa) {
}
