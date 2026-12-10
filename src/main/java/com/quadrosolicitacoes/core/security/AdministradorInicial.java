package com.quadrosolicitacoes.core.security;

import com.quadrosolicitacoes.usuario.Papel;
import com.quadrosolicitacoes.usuario.UsuarioRepository;
import com.quadrosolicitacoes.usuario.UsuarioService;
import com.quadrosolicitacoes.usuario.dto.UsuarioCreateRequest;
import jakarta.validation.Validator;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.admin.inicial.enabled", havingValue = "true")
public class AdministradorInicial implements CommandLineRunner {
    private final UsuarioRepository repository;
    private final UsuarioService service;
    private final Validator validator;
    private final String email;
    private final String senha;

    public AdministradorInicial(UsuarioRepository repository, UsuarioService service, Validator validator,
            @Value("${ADMIN_EMAIL}") String email, @Value("${ADMIN_PASSWORD}") String senha) {
        this.repository = repository;
        this.service = service;
        this.validator = validator;
        this.email = email;
        this.senha = senha;
    }

    @Override
    public void run(String... args) {
        if (repository.existsByPapel(Papel.ADMIN)) return;
        UsuarioCreateRequest form = new UsuarioCreateRequest("Administrador", email, senha, Papel.ADMIN);
        if (!validator.validate(form).isEmpty()) {
            throw new IllegalArgumentException("Verifique o e-mail e a força da senha do administrador inicial");
        }
        service.salvar(form);
    }
}
