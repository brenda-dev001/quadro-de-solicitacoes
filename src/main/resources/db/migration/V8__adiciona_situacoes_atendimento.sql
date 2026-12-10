ALTER TABLE tb_solicitacao DROP CONSTRAINT IF EXISTS tb_solicitacao_status_check;
ALTER TABLE tb_solicitacao ADD CONSTRAINT tb_solicitacao_status_check
    CHECK (status IN ('ABERTA', 'EM_ANDAMENTO', 'PENDENTE', 'RECUSADA', 'CONCLUIDA', 'CANCELADA'));
