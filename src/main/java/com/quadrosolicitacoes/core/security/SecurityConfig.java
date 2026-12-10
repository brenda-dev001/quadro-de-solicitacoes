package com.quadrosolicitacoes.core.security;

import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.JdbcUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.function.Supplier;

@Configuration
public class SecurityConfig {
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, UsuarioLogado usuarioLogado) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/css/**", "/js/**", "/favicon.ico", "/error").permitAll()
                .requestMatchers("/usuarios/**", "/categorias/**").hasRole("ADMIN")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/solicitacoes").hasRole("FUNCIONARIO")
                .requestMatchers("/solicitacoes/*/assumir", "/solicitacoes/*/concluir",
                        "/solicitacoes/*/recusar", "/solicitacoes/*/pendente", "/solicitacoes/*/retomar").hasRole("TECNICO")
                .requestMatchers("/solicitacoes/*/cancelar").hasRole("FUNCIONARIO")
                .requestMatchers("/solicitacoes/nova").hasRole("FUNCIONARIO")
                .anyRequest().authenticated())
            .formLogin(form -> form.loginPage("/login")
                .defaultSuccessUrl("/", true).failureUrl("/login?erro").permitAll())
            .logout(logout -> logout.logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true).deleteCookies("JSESSIONID"))
            .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
                if ("true".equals(request.getHeader("HX-Request"))) {
                    response.setHeader("HX-Redirect", request.getContextPath() + "/login");
                    response.setStatus(401);
                } else {
                    response.sendRedirect(request.getContextPath() + "/login");
                }
            }))
            .csrf(csrf -> csrf.csrfTokenRequestHandler(new TokenRequestHandler()));
        http.addFilterAfter(new IdentidadeFilter(usuarioLogado),
                org.springframework.security.web.access.intercept.AuthorizationFilter.class);
        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService(DataSource dataSource) {
        JdbcUserDetailsManager manager = new JdbcUserDetailsManager(dataSource);
        manager.setUsersByUsernameQuery("select email, senha, true from tb_usuarios where lower(email) = lower(?)");
        manager.setAuthoritiesByUsernameQuery("select email, 'ROLE_' || papel from tb_usuarios where lower(email) = lower(?)");
        return manager;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new DelegatingPasswordEncoder("argon2", java.util.Map.of(
                "argon2", Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()));
    }
}

final class TokenRequestHandler implements CsrfTokenRequestHandler {
    private final CsrfTokenRequestHandler delegate = new XorCsrfTokenRequestAttributeHandler();

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> supplier) {
        delegate.handle(request, response, supplier);
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        response.setHeader(token.getHeaderName(), token.getToken());
    }

    @Override
    public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken token) {
        return delegate.resolveCsrfTokenValue(request, token);
    }
}
