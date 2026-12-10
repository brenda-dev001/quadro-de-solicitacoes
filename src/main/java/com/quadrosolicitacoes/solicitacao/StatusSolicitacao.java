package com.quadrosolicitacoes.solicitacao;

public enum StatusSolicitacao {
    ABERTA("Aberta"),
    EM_ANDAMENTO("Em andamento"),
    PENDENTE("Pendente"),
    RECUSADA("Recusada"),
    CONCLUIDA("Concluída"),
    CANCELADA("Cancelada");

    private final String descricao;

    StatusSolicitacao(String descricao) {
        this.descricao = descricao;
    }

    public boolean isEncerrada() {
        return this == CONCLUIDA || this == CANCELADA || this == RECUSADA;
    }

    public String getDescricao() {
        return descricao;
    }
}
