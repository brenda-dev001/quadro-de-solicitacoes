package com.quadrosolicitacoes.report;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import com.quadrosolicitacoes.common.exception.EntidadeNaoEncontradaException;
import com.quadrosolicitacoes.core.report.JaspersoftUtil;
import com.quadrosolicitacoes.core.security.UsuarioLogado;
import com.quadrosolicitacoes.usuario.Papel;
import com.quadrosolicitacoes.usuario.UsuarioRepository;

@Service
public class RelatoriosService {
    private final JaspersoftUtil jaspersoftUtil;
    private final UsuarioRepository usuarios;
    private final UsuarioLogado usuarioLogado;

    public RelatoriosService(JaspersoftUtil jaspersoftUtil, UsuarioRepository usuarios, UsuarioLogado usuarioLogado) {
        this.jaspersoftUtil = jaspersoftUtil;
        this.usuarios = usuarios;
        this.usuarioLogado = usuarioLogado;
    }

    public byte[] gerarSolicitacoesFuncionario(Long funcionarioId) {
        var atual = usuarioLogado.atual();
        if (atual.getPapel() == Papel.FUNCIONARIO && !atual.getId().equals(funcionarioId)) {
            throw new AccessDeniedException("Você pode gerar apenas o seu relatório.");
        }
        var funcionario = usuarios.findByIdAndPapel(funcionarioId, Papel.FUNCIONARIO)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Funcionário não encontrado"));

        Map<String, Object> parametros = new HashMap<>();
        parametros.put("FUNCIONARIO_ID", funcionario.getId());
        parametros.put("FUNCIONARIO_NOME", funcionario.getNome());
        parametros.put("FUNCIONARIO_EMAIL", funcionario.getEmail());
        parametros.put("REPORT_LOCALE", Locale.of("pt", "BR"));
        parametros.put("REPORT_TIME_ZONE", TimeZone.getTimeZone("America/Sao_Paulo"));
        return jaspersoftUtil.gerarRelatorio("/relatorios/SolicitacoesFuncionario.jasper", parametros);
    }
}
