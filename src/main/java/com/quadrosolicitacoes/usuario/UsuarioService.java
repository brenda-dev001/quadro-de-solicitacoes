package com.quadrosolicitacoes.usuario;

import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.quadrosolicitacoes.usuario.dto.UsuarioCreateRequest;
import com.quadrosolicitacoes.common.exception.RegraNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.quadrosolicitacoes.usuario.dto.UsuarioResponse;
import com.quadrosolicitacoes.usuario.dto.UsuarioListagemResponse;
import com.quadrosolicitacoes.usuario.dto.UsuarioUpdateRequest;
import com.quadrosolicitacoes.common.exception.EntidadeNaoEncontradaException;
import com.quadrosolicitacoes.solicitacao.SolicitacaoRepository;
import com.quadrosolicitacoes.comentario.ComentarioRepository;

@Service
@Transactional(readOnly = true)
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;

    private final PasswordEncoder passwordEncoder;
    private final SolicitacaoRepository solicitacoes;
    private final ComentarioRepository comentarios;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
            SolicitacaoRepository solicitacoes, ComentarioRepository comentarios) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.solicitacoes = solicitacoes;
        this.comentarios = comentarios;
    }

    @Transactional
    public void salvar(UsuarioCreateRequest form) {
        String email = form.email().strip().toLowerCase(Locale.ROOT);
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new RegraNegocioException("Já existe um usuário com este e-mail");
        }
        usuarioRepository.save(new Usuario(null, form.nome().strip(), email,
                passwordEncoder.encode(form.senha()), form.papel()));
    }

    public List<UsuarioResponse> buscarPeloNome(String nome, Papel papel) {
        return usuarioRepository.findByNomeContainingIgnoreCaseAndPapelOrderByNomeAsc(nome, papel)
                .stream().map(usuario -> new UsuarioResponse(usuario.getId(), usuario.getNome())).toList();
    }

    public Page<UsuarioListagemResponse> pesquisar(String nome, Papel papel, Pageable pageable) {
        var pagina = papel == null
                ? usuarioRepository.findByNomeContainingIgnoreCase(nome.strip(), pageable)
                : usuarioRepository.findByNomeContainingIgnoreCaseAndPapel(nome.strip(), papel, pageable);
        return pagina.map(usuario -> new UsuarioListagemResponse(usuario.getId(), usuario.getNome(),
                usuario.getEmail(), usuario.getPapel()));
    }

    public UsuarioUpdateRequest buscarParaEdicao(Long id) {
        var usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Usuário não encontrado"));
        return new UsuarioUpdateRequest(usuario.getNome(), usuario.getEmail());
    }

    public UsuarioListagemResponse buscarDados(Long id) {
        var usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Usuário não encontrado"));
        return new UsuarioListagemResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPapel());
    }

    public String motivoBloqueioExclusao(Long id, Long usuarioAtualId) {
        if (id.equals(usuarioAtualId)) {
            return "Você não pode excluir a própria conta.";
        }
        if (solicitacoes.existsBySolicitanteIdOrTecnicoResponsavelId(id, id) || comentarios.existsByAutorId(id)) {
            return "Este usuário possui solicitações ou comentários vinculados.";
        }
        return null;
    }

    @Transactional
    public void remover(Long id, Long usuarioAtualId) {
        var usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Usuário não encontrado"));
        String motivo = motivoBloqueioExclusao(id, usuarioAtualId);
        if (motivo != null) throw new RegraNegocioException(motivo);
        usuarioRepository.delete(usuario);
        usuarioRepository.flush();
    }

    @Transactional
    public void atualizar(Long id, UsuarioUpdateRequest form) {
        var usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Usuário não encontrado"));
        String email = form.email().strip().toLowerCase(Locale.ROOT);
        if (usuarioRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new RegraNegocioException("Já existe um usuário com este e-mail");
        }
        usuario.setNome(form.nome().strip());
        usuario.setEmail(email);
        usuarioRepository.saveAndFlush(usuario);
    }
}
