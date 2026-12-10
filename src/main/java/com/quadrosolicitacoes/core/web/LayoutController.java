package com.quadrosolicitacoes.core.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import com.quadrosolicitacoes.solicitacao.SolicitacaoRepository;
import com.quadrosolicitacoes.solicitacao.StatusSolicitacao;
import org.springframework.web.bind.annotation.GetMapping;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HtmxRequest;

@Controller
public class LayoutController {
    private final SolicitacaoRepository solicitacaoRepository;
    private final com.quadrosolicitacoes.core.security.UsuarioLogado usuarioLogado;

    public LayoutController(SolicitacaoRepository solicitacaoRepository, com.quadrosolicitacoes.core.security.UsuarioLogado usuarioLogado) {
        this.solicitacaoRepository = solicitacaoRepository;
        this.usuarioLogado = usuarioLogado;
    }

    @GetMapping({"/", "/index.html"})
    public String index(HtmxRequest htmxRequest, Model model) {
        model.addAttribute("abertas", contar(StatusSolicitacao.ABERTA));
        model.addAttribute("andamento", contar(StatusSolicitacao.EM_ANDAMENTO));
        model.addAttribute("concluidas", contar(StatusSolicitacao.CONCLUIDA));
        model.addAttribute("recusadas", contar(StatusSolicitacao.RECUSADA));
        return htmxRequest.isHtmxRequest() ? "index :: conteudo" : "index";
    }

    private long contar(StatusSolicitacao status) {
        var usuario = usuarioLogado.atual();
        if (usuario.getPapel() == com.quadrosolicitacoes.usuario.Papel.FUNCIONARIO) {
            return solicitacaoRepository.countByStatusAndSolicitanteId(status, usuario.getId());
        }
        return solicitacaoRepository.countByStatus(status);
    }

    @GetMapping("/layout/menu-atualizado")
    public String obterMenuAtualizado() {
        return "layout/fragments/menu :: menu";
    }
}
