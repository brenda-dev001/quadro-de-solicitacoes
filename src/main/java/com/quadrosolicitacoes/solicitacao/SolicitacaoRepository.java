package com.quadrosolicitacoes.solicitacao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SolicitacaoRepository extends JpaRepository<Solicitacao, Long>,
        JpaSpecificationExecutor<Solicitacao> {
    long countByStatusAndSolicitanteId(StatusSolicitacao status, Long solicitanteId);
    long countByStatusAndSolicitanteIdAndPendenciaVistaSolicitanteFalse(StatusSolicitacao status, Long solicitanteId);
    long countByStatusAndTecnicoResponsavelIdAndPendenciaVistaTecnicoFalse(StatusSolicitacao status, Long tecnicoId);
    long countByStatus(StatusSolicitacao status);
    boolean existsBySolicitanteIdOrTecnicoResponsavelId(Long solicitanteId, Long tecnicoId);
}
