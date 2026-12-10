package com.quadrosolicitacoes.usuario;

import java.util.List;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.quadrosolicitacoes.usuario.dto.UsuarioCreateRequest;
import com.quadrosolicitacoes.common.exception.RegraNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.quadrosolicitacoes.usuario.dto.UsuarioResponse;

@Service
@Transactional(readOnly = true)
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;

    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void salvar(UsuarioCreateRequest form) {
        String email = form.email().strip().toLowerCase(Locale.ROOT);
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new RegraNegocioException("Já existe um usuário com este e-mail");
        }
        usuarioRepository.save(new Usuario(null, form.nome().strip(), email,
                passwordEncoder.encode(form.senha()), form.papel()));
    }

    public List<UsuarioResponse> buscarPeloNome(String nome, Papel papel) {
        return usuarioRepository.findByNomeContainingIgnoreCaseAndPapelOrderByNomeAsc(nome, papel)
                .stream().map(usuario -> new UsuarioResponse(usuario.getId(), usuario.getNome())).toList();
    }
}
