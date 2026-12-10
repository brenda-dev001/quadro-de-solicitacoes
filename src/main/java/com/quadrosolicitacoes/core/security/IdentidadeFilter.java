package com.quadrosolicitacoes.core.security;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

public class IdentidadeFilter extends OncePerRequestFilter {
    private final UsuarioLogado usuarioLogado;

    public IdentidadeFilter(UsuarioLogado usuarioLogado) {
        this.usuarioLogado = usuarioLogado;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getPrincipal()) && usuarioLogado.atualOuNull() == null) {
            new SecurityContextLogoutHandler().logout(request, response, authentication);
            if ("true".equals(request.getHeader("HX-Request"))) {
                response.setHeader("HX-Redirect", request.getContextPath() + "/login");
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            } else {
                response.sendRedirect(request.getContextPath() + "/login");
            }
            return;
        }
        if (!"POST".equals(request.getMethod()) || !request.getRequestURI().substring(request.getContextPath().length()).startsWith("/solicitacoes")) {
            chain.doFilter(request, response);
            return;
        }
        var usuario = usuarioLogado.atual();
        Map<String, String[]> parametros = new HashMap<>(request.getParameterMap());
        for (String campo : new String[]{"solicitanteId", "tecnicoId", "autorId"}) {
            parametros.put(campo, new String[]{usuario.getId().toString()});
        }
        for (String campo : new String[]{"nomeSolicitante", "nomeTecnico", "nomeAutor"}) {
            parametros.put(campo, new String[]{usuario.getNome()});
        }
        chain.doFilter(new HttpServletRequestWrapper(request) {
            @Override public String getParameter(String name) {
                String[] values = parametros.get(name);
                return values == null ? null : values[0];
            }
            @Override public Map<String, String[]> getParameterMap() { return parametros; }
            @Override public String[] getParameterValues(String name) { return parametros.get(name); }
            @Override public java.util.Enumeration<String> getParameterNames() {
                return java.util.Collections.enumeration(parametros.keySet());
            }
        }, response);
    }
}
