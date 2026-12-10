package com.quadrosolicitacoes.usuario;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.validation.Valid;
import io.github.wimdeblauwe.htmx.spring.boot.mvc.HtmxRequest;
import com.quadrosolicitacoes.usuario.dto.UsuarioCreateRequest;
import com.quadrosolicitacoes.common.exception.RegraNegocioException;

@Controller
@RequestMapping("/usuarios")
public class UsuarioController {
    private final UsuarioService service;

    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    @ModelAttribute("papeis")
    public Papel[] papeis() {
        return Papel.values();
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
}
