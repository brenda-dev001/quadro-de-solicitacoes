package com.quadrosolicitacoes.usuario;

import org.springframework.stereotype.Controller;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.server.ResponseStatusException;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HtmxRequest;
import com.quadrosolicitacoes.usuario.dto.UsuarioCreateRequest;
import com.quadrosolicitacoes.usuario.dto.UsuarioUpdateRequest;
import com.quadrosolicitacoes.common.exception.RegraNegocioException;
import com.quadrosolicitacoes.core.web.pagination.PageWrapper;
import com.quadrosolicitacoes.core.security.UsuarioLogado;

@Controller
@RequestMapping("/usuarios")
public class UsuarioController {
    private final UsuarioService service;
    private final UsuarioLogado usuarioLogado;

    public UsuarioController(UsuarioService service, UsuarioLogado usuarioLogado) {
        this.service = service;
        this.usuarioLogado = usuarioLogado;
    }

    @ModelAttribute("papeis")
    public Papel[] papeis() {
        return Papel.values();
    }

    @GetMapping
    public String listar(@RequestParam(defaultValue = "") String nome,
            @RequestParam(required = false) Papel papel,
            @PageableDefault(size = 7, sort = {"nome", "id"}) Pageable pageable,
            Model model, HttpServletRequest request, HtmxRequest htmxRequest) {
        if (pageable.getSort().stream().anyMatch(ordem ->
                !java.util.Set.of("id", "nome", "email", "papel").contains(ordem.getProperty()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecione uma coluna válida para ordenar");
        }
        model.addAttribute("nome", nome);
        model.addAttribute("papelSelecionado", papel);
        model.addAttribute("pesquisaRealizada", !nome.isBlank() || papel != null);
        model.addAttribute("pagina", new PageWrapper<>(service.pesquisar(nome, papel, pageable), request));
        return htmxRequest.isHtmxRequest() ? "usuarios/lista :: conteudo" : "usuarios/lista";
    }

    @GetMapping("/novo")
    public String novo(UsuarioCreateRequest form, HtmxRequest request) {
        return formulario(request);
    }

    @PostMapping
    public String cadastrar(@Valid UsuarioCreateRequest form, BindingResult result,
            Model model, RedirectAttributes redirect, HtmxRequest request) {
        if (!result.hasErrors()) {
            try {
                service.salvar(form);
                redirect.addFlashAttribute("usuarioCadastrado", true);
                return "redirect:/usuarios/novo";
            } catch (RegraNegocioException ex) {
                result.rejectValue("email", "duplicado", ex.getMessage());
            } catch (org.springframework.dao.DataIntegrityViolationException ex) {
                result.rejectValue("email", "duplicado", "Já existe um usuário com este e-mail");
            }
        }
        return formulario(request);
    }

    private String formulario(HtmxRequest request) {
        return request.isHtmxRequest() ? "usuarios/create :: formulario" : "usuarios/create";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model, HtmxRequest request) {
        model.addAttribute("id", id);
        model.addAttribute("usuarioUpdateRequest", service.buscarParaEdicao(id));
        return formularioEdicao(request);
    }

    @PutMapping("/{id}")
    public String atualizar(@PathVariable Long id, @Valid UsuarioUpdateRequest form, BindingResult result,
            Model model, RedirectAttributes redirect, HtmxRequest htmxRequest,
            Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        model.addAttribute("id", id);
        var atual = service.buscarParaEdicao(id);
        if (!result.hasErrors()) {
            try {
                service.atualizar(id, form);
                boolean emailProprioAlterado = atual.email().equalsIgnoreCase(authentication.getName())
                        && !atual.email().equalsIgnoreCase(form.email().strip());
                if (emailProprioAlterado) {
                    new SecurityContextLogoutHandler().logout(request, response, authentication);
                    return htmxRequest.isHtmxRequest() ? "redirect:htmx:/login?emailAlterado" : "redirect:/login?emailAlterado";
                }
                redirect.addFlashAttribute("usuarioAtualizado", true);
                return htmxRequest.isHtmxRequest() ? "redirect:htmx:location:/usuarios" : "redirect:/usuarios";
            } catch (RegraNegocioException ex) {
                result.rejectValue("email", "duplicado", ex.getMessage());
            } catch (org.springframework.dao.DataIntegrityViolationException ex) {
                result.rejectValue("email", "duplicado", "Já existe um usuário com este e-mail");
            }
        }
        return formularioEdicao(htmxRequest);
    }

    private String formularioEdicao(HtmxRequest request) {
        return request.isHtmxRequest() ? "usuarios/edit :: formulario" : "usuarios/edit";
    }

    @GetMapping("/{id}")
    public String detalhes(@PathVariable Long id, Model model, HtmxRequest request) {
        model.addAttribute("usuario", service.buscarDados(id));
        model.addAttribute("motivoBloqueio", service.motivoBloqueioExclusao(id, usuarioLogado.atual().getId()));
        model.addAttribute("dialogo", request.isHtmxRequest());
        return request.isHtmxRequest() ? "usuarios/detalhes :: painel" : "usuarios/detalhes";
    }

    @DeleteMapping("/{id}")
    public String remover(@PathVariable Long id, RedirectAttributes redirect, HtmxRequest request) {
        try {
            service.remover(id, usuarioLogado.atual().getId());
            redirect.addFlashAttribute("usuarioExcluido", true);
        } catch (RegraNegocioException ex) {
            redirect.addFlashAttribute("erroUsuario", ex.getMessage());
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            redirect.addFlashAttribute("erroUsuario", "Este usuário possui solicitações ou comentários vinculados.");
        }
        return request.isHtmxRequest() ? "redirect:htmx:location:/usuarios" : "redirect:/usuarios";
    }
}
