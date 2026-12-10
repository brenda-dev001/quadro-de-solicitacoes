package com.quadrosolicitacoes.core.security;

import com.quadrosolicitacoes.usuario.Usuario;
import com.quadrosolicitacoes.usuario.UsuarioRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@Component
@ControllerAdvice
public class UsuarioLogado {
    private final UsuarioRepository repository;

    public UsuarioLogado(UsuarioRepository repository) {
        this.repository = repository;
    }

    @ModelAttribute("usuarioLogado")
    public Usuario atualOuNull() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) return null;
        return repository.findByEmailIgnoreCase(auth.getName()).orElse(null);
    }

    public Usuario atual() {
        Usuario usuario = atualOuNull();
        if (usuario == null) throw new AccessDeniedException("Faça login para continuar");
        return usuario;
    }
}
