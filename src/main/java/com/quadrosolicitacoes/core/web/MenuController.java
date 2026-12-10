package com.quadrosolicitacoes.core.web;

import com.quadrosolicitacoes.solicitacao.SolicitacaoService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

@Controller
@ControllerAdvice
public class MenuController {
    private final SolicitacaoService service;

    public MenuController(SolicitacaoService service) {
        this.service = service;
    }

    @ModelAttribute("totalPendentes")
    public long totalPendentes() {
        return service.contarPendenciasNaoLidas();
    }

    @GetMapping("/layout/pendentes")
    public String contadorPendentes() {
        return "layout/fragments/menu :: contadorPendentes";
    }
}
