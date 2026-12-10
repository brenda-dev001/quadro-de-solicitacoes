package com.quadrosolicitacoes.usuario;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
    boolean existsByPapel(Papel papel);
    Optional<Usuario> findByIdAndPapel(Long id, Papel papel);
    List<Usuario> findByNomeContainingIgnoreCaseAndPapelOrderByNomeAsc(String nome, Papel papel);
    Page<Usuario> findByNomeContainingIgnoreCase(String nome, Pageable pageable);
    Page<Usuario> findByNomeContainingIgnoreCaseAndPapel(String nome, Papel papel, Pageable pageable);
}
