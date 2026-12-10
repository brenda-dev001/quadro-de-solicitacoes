package com.quadrosolicitacoes.report;

import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.quadrosolicitacoes.core.security.UsuarioLogado;
import com.quadrosolicitacoes.usuario.Papel;
import com.quadrosolicitacoes.usuario.UsuarioService;
import com.quadrosolicitacoes.usuario.dto.UsuarioResponse;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HtmxRequest;

@Controller
public class RelatoriosController {
    private final RelatoriosService service;
    private final UsuarioService usuarios;
    private final UsuarioLogado usuarioLogado;

    public RelatoriosController(RelatoriosService service, UsuarioService usuarios, UsuarioLogado usuarioLogado) {
        this.service = service;
        this.usuarios = usuarios;
        this.usuarioLogado = usuarioLogado;
    }

    @GetMapping("/relatorios")
    public String formulario(Model model, HtmxRequest request) {
        var atual = usuarioLogado.atual();
        model.addAttribute("funcionarios", atual.getPapel() == Papel.FUNCIONARIO
                ? List.of(new UsuarioResponse(atual.getId(), atual.getNome()))
                : usuarios.buscarPeloNome("", Papel.FUNCIONARIO));
        return request.isHtmxRequest() ? "relatorios/solicitacoes :: conteudo" : "relatorios/solicitacoes";
    }

    @GetMapping(value = "/relatorios/solicitacoes", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> gerar(@RequestParam Long funcionarioId) {
        if (funcionarioId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecione um funcionário válido");
        }
        byte[] pdf = service.gerarSolicitacoesFuncionario(funcionarioId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=SolicitacoesFuncionario-" + funcionarioId + ".pdf")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(pdf);
    }
}
