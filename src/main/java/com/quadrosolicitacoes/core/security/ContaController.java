package com.quadrosolicitacoes.core.security;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import com.quadrosolicitacoes.usuario.dto.UsuarioListagemResponse;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HtmxRequest;

@Controller
public class ContaController {
    private final UsuarioLogado usuarioLogado;

    public ContaController(UsuarioLogado usuarioLogado) {
        this.usuarioLogado = usuarioLogado;
    }

    @GetMapping("/conta")
    public String detalhes(Model model, HtmxRequest request) {
        var atual = usuarioLogado.atual();
        model.addAttribute("conta", new UsuarioListagemResponse(atual.getId(), atual.getNome(), atual.getEmail(), atual.getPapel()));
        return request.isHtmxRequest() ? "conta/detalhes :: conteudo" : "conta/detalhes";
    }
}
