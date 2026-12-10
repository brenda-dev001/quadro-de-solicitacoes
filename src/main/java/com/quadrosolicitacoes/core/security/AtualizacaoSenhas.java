package com.quadrosolicitacoes.core.security;

import com.quadrosolicitacoes.usuario.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(1)
public class AtualizacaoSenhas implements CommandLineRunner {
    private final UsuarioRepository repository;
    private final PasswordEncoder encoder;

    public AtualizacaoSenhas(UsuarioRepository repository, PasswordEncoder encoder) {
        this.repository = repository;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        for (var usuario : repository.findAll()) {
            if (!usuario.getSenha().startsWith("{")) {
                usuario.setSenha(encoder.encode(usuario.getSenha()));
            }
        }
    }
}
