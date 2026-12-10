package com.quadrosolicitacoes.solicitacao;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.quadrosolicitacoes.categoria.CategoriaRepository;
import com.quadrosolicitacoes.common.enums.Status;
import com.quadrosolicitacoes.common.exception.EntidadeNaoEncontradaException;
import com.quadrosolicitacoes.common.exception.RegraNegocioException;
import com.quadrosolicitacoes.solicitacao.dto.SolicitacaoAtendimentoRequest;
import com.quadrosolicitacoes.solicitacao.dto.SolicitacaoCancelamentoRequest;
import com.quadrosolicitacoes.solicitacao.dto.SolicitacaoCreateRequest;
import com.quadrosolicitacoes.solicitacao.dto.SolicitacaoResponse;
import com.quadrosolicitacoes.solicitacao.dto.SolicitacaoSearchRequest;
import com.quadrosolicitacoes.usuario.Papel;
import com.quadrosolicitacoes.usuario.Usuario;
import com.quadrosolicitacoes.usuario.UsuarioRepository;
import com.quadrosolicitacoes.usuario.dto.UsuarioResponse;

@Service
@Transactional(readOnly = true)
public class SolicitacaoService {
    private final SolicitacaoRepository solicitacaoRepository;
    private final CategoriaRepository categoriaRepository;
    private final com.quadrosolicitacoes.comentario.ComentarioRepository comentarioRepository;
    private final UsuarioRepository usuarioRepository;
    private final com.quadrosolicitacoes.core.security.UsuarioLogado usuarioLogado;

    public SolicitacaoService(SolicitacaoRepository solicitacaoRepository,
            CategoriaRepository categoriaRepository, UsuarioRepository usuarioRepository,
            com.quadrosolicitacoes.core.security.UsuarioLogado usuarioLogado,
            com.quadrosolicitacoes.comentario.ComentarioRepository comentarioRepository) {
        this.solicitacaoRepository = solicitacaoRepository;
        this.categoriaRepository = categoriaRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioLogado = usuarioLogado;
        this.comentarioRepository = comentarioRepository;
    }

    @Transactional
    public Long salvar(SolicitacaoCreateRequest form) {
        Solicitacao solicitacao = new Solicitacao();
        solicitacao.setDescricao(form.descricao().strip());
        solicitacao.setCategoria(categoriaRepository.findByIdAndStatus(form.categoriaId(), Status.ATIVO)
                .orElseThrow(() -> new RegraNegocioException("Selecione uma categoria ativa")));
        solicitacao.setSolicitante(usuarioRepository.findByIdAndPapel(form.solicitanteId(), Papel.FUNCIONARIO)
                .orElseThrow(() -> new RegraNegocioException("Selecione um funcionário válido")));
        solicitacao.setStatus(StatusSolicitacao.ABERTA);
        return solicitacaoRepository.save(solicitacao).getId();
    }

    public Page<SolicitacaoResponse> pesquisar(SolicitacaoSearchRequest filtro, Pageable pageable) {
        var spec = SolicitacaoSpecs.comFiltros(filtro);
        var usuario = usuarioLogado.atual();
        if (usuario.getPapel() == Papel.FUNCIONARIO) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("solicitante").get("id"), usuario.getId()));
        }
        return solicitacaoRepository.findAll(spec, pageable).map(this::toResponse);
    }

    public SolicitacaoResponse buscarPorId(Long id) {
        return toResponse(buscar(id));
    }

    public List<UsuarioResponse> buscarParticipantes(Long id, String nome) {
        Solicitacao solicitacao = buscar(id);
        List<Usuario> participantes = new ArrayList<>();
        if (solicitacao.getSolicitante() != null) participantes.add(solicitacao.getSolicitante());
        if (solicitacao.getTecnicoResponsavel() != null) participantes.add(solicitacao.getTecnicoResponsavel());
        String termo = nome == null ? "" : nome.toLowerCase(java.util.Locale.ROOT);
        return participantes.stream().filter(usuario -> usuario.getNome().toLowerCase(java.util.Locale.ROOT).contains(termo))
                .map(usuario -> new UsuarioResponse(usuario.getId(), usuario.getNome())).toList();
    }

    @Transactional
    public void assumir(Long id, SolicitacaoAtendimentoRequest request) {
        Solicitacao solicitacao = buscar(id);
        if (solicitacao.getStatus() != StatusSolicitacao.ABERTA) {
            throw new RegraNegocioException("Somente solicitações abertas podem ser assumidas");
        }
        Usuario tecnico = usuarioRepository.findByIdAndPapel(request.tecnicoId(), Papel.TECNICO)
                .orElseThrow(() -> new RegraNegocioException("Selecione um técnico válido"));
        solicitacao.setTecnicoResponsavel(tecnico);
        solicitacao.setStatus(StatusSolicitacao.EM_ANDAMENTO);
        solicitacaoRepository.save(solicitacao);
    }

    @Transactional
    public void concluir(Long id, SolicitacaoAtendimentoRequest request) {
        Solicitacao solicitacao = buscar(id);
        if (solicitacao.getStatus() != StatusSolicitacao.EM_ANDAMENTO) {
            throw new RegraNegocioException("Somente solicitações em andamento podem ser concluídas");
        }
        if (solicitacao.getTecnicoResponsavel() == null
                || !Objects.equals(solicitacao.getTecnicoResponsavel().getId(), request.tecnicoId())) {
            throw new RegraNegocioException("Somente o técnico responsável pode concluir a solicitação");
        }
        solicitacao.setStatus(StatusSolicitacao.CONCLUIDA);
        solicitacaoRepository.save(solicitacao);
    }

    @Transactional
    public void cancelar(Long id, SolicitacaoCancelamentoRequest request) {
        Solicitacao solicitacao = buscar(id);
        if (solicitacao.getStatus() != StatusSolicitacao.ABERTA) {
            throw new RegraNegocioException("Somente solicitações abertas podem ser canceladas");
        }
        if (solicitacao.getSolicitante() == null
                || !Objects.equals(solicitacao.getSolicitante().getId(), request.solicitanteId())) {
            throw new RegraNegocioException("Somente o funcionário solicitante pode cancelar a solicitação");
        }
        solicitacao.setStatus(StatusSolicitacao.CANCELADA);
        solicitacaoRepository.save(solicitacao);
    }

    @Transactional
    public void recusar(Long id, String justificativa) {
        Solicitacao solicitacao = buscar(id);
        Usuario tecnico = tecnicoLogado();
        if (solicitacao.getStatus().isEncerrada()) {
            throw new RegraNegocioException("Solicitações encerradas não podem ser recusadas");
        }
        if (solicitacao.getStatus() != StatusSolicitacao.ABERTA) verificarResponsavel(solicitacao, tecnico);
        registrarJustificativa(solicitacao, tecnico, "Solicitação recusada: ", justificativa);
        solicitacao.setTecnicoResponsavel(tecnico);
        solicitacao.setStatus(StatusSolicitacao.RECUSADA);
    }

    @Transactional
    public void deixarPendente(Long id, String justificativa) {
        Solicitacao solicitacao = buscar(id);
        Usuario tecnico = tecnicoLogado();
        verificarResponsavel(solicitacao, tecnico);
        if (solicitacao.getStatus() != StatusSolicitacao.EM_ANDAMENTO) {
            throw new RegraNegocioException("Somente atendimentos em andamento podem ficar pendentes");
        }
        registrarJustificativa(solicitacao, tecnico, "Aguardando informação: ", justificativa);
        solicitacao.setStatus(StatusSolicitacao.PENDENTE);
        solicitacao.setPendenciaVistaSolicitante(false);
        solicitacao.setPendenciaVistaTecnico(true);
    }

    @Transactional
    public void retomar(Long id) {
        Solicitacao solicitacao = buscar(id);
        verificarResponsavel(solicitacao, tecnicoLogado());
        if (solicitacao.getStatus() != StatusSolicitacao.PENDENTE) {
            throw new RegraNegocioException("Somente solicitações pendentes podem ser retomadas");
        }
        solicitacao.setStatus(StatusSolicitacao.EM_ANDAMENTO);
    }

    public long contarPendenciasNaoLidas() {
        Usuario usuario = usuarioLogado.atualOuNull();
        if (usuario == null) return 0;
        if (usuario.getPapel() == Papel.FUNCIONARIO) {
            return solicitacaoRepository.countByStatusAndSolicitanteIdAndPendenciaVistaSolicitanteFalse(
                    StatusSolicitacao.PENDENTE, usuario.getId());
        }
        if (usuario.getPapel() == Papel.TECNICO) {
            return solicitacaoRepository.countByStatusAndTecnicoResponsavelIdAndPendenciaVistaTecnicoFalse(
                    StatusSolicitacao.PENDENTE, usuario.getId());
        }
        return 0;
    }

    @Transactional
    public void marcarPendenciaComoVista(Long id) {
        Solicitacao solicitacao = buscar(id);
        if (solicitacao.getStatus() != StatusSolicitacao.PENDENTE) return;
        Long usuarioId = usuarioLogado.atual().getId();
        if (Objects.equals(solicitacao.getSolicitante().getId(), usuarioId)) {
            solicitacao.setPendenciaVistaSolicitante(true);
        }
        if (solicitacao.getTecnicoResponsavel() != null
                && Objects.equals(solicitacao.getTecnicoResponsavel().getId(), usuarioId)) {
            solicitacao.setPendenciaVistaTecnico(true);
        }
    }

    private Usuario tecnicoLogado() {
        Usuario tecnico = usuarioLogado.atual();
        if (tecnico.getPapel() != Papel.TECNICO) {
            throw new org.springframework.security.access.AccessDeniedException("Ação restrita aos técnicos");
        }
        return tecnico;
    }

    private void verificarResponsavel(Solicitacao solicitacao, Usuario tecnico) {
        if (solicitacao.getTecnicoResponsavel() == null
                || !Objects.equals(solicitacao.getTecnicoResponsavel().getId(), tecnico.getId())) {
            throw new RegraNegocioException("Somente o técnico responsável pode alterar este atendimento");
        }
    }

    private void registrarJustificativa(Solicitacao solicitacao, Usuario tecnico, String prefixo, String justificativa) {
        if (justificativa == null || justificativa.isBlank() || justificativa.length() > 5000) {
            throw new RegraNegocioException("Informe uma justificativa de até 5000 caracteres");
        }
        comentarioRepository.save(new com.quadrosolicitacoes.comentario.Comentario(prefixo + justificativa.strip(), tecnico, solicitacao));
    }

    private Solicitacao buscar(Long id) {
        Solicitacao solicitacao = solicitacaoRepository.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Solicitação não encontrada"));
        var usuario = usuarioLogado.atual();
        if (usuario.getPapel() == Papel.FUNCIONARIO && !Objects.equals(solicitacao.getSolicitante().getId(), usuario.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Acesso restrito ao solicitante");
        }
        return solicitacao;
    }

    private SolicitacaoResponse toResponse(Solicitacao solicitacao) {
        return new SolicitacaoResponse(solicitacao.getId(), solicitacao.getDescricao(), solicitacao.getStatus(),
                solicitacao.getDataCriacao(),
                solicitacao.getCategoria() != null ? solicitacao.getCategoria().getId() : null,
                solicitacao.getCategoria() != null ? solicitacao.getCategoria().getNome() : null,
                solicitacao.getSolicitante() != null ? solicitacao.getSolicitante().getId() : null,
                solicitacao.getSolicitante() != null ? solicitacao.getSolicitante().getNome() : null,
                solicitacao.getTecnicoResponsavel() != null ? solicitacao.getTecnicoResponsavel().getId() : null,
                solicitacao.getTecnicoResponsavel() != null ? solicitacao.getTecnicoResponsavel().getNome() : null);
    }
}
