package com.quadrosolicitacoes.usuario.dto;

import com.quadrosolicitacoes.usuario.Papel;

public record UsuarioListagemResponse(Long id, String nome, String email, Papel papel) { }
