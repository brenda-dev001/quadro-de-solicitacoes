package com.quadrosolicitacoes.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.quadrosolicitacoes.usuario.*;
import com.quadrosolicitacoes.categoria.*;
import com.quadrosolicitacoes.solicitacao.*;
import com.quadrosolicitacoes.comentario.ComentarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest(properties = "spring.profiles.active=test")
@Transactional
class SegurancaWebTests {
    @Autowired WebApplicationContext context;
    @Autowired UsuarioRepository usuarios;
    @Autowired CategoriaRepository categorias;
    @Autowired SolicitacaoRepository solicitacoes;
    @Autowired ComentarioRepository comentarios;
    @Autowired PasswordEncoder encoder;
    MockMvc mvc;
    Usuario admin, funcionario, outro, tecnico, outroTecnico;
    Categoria categoria;

    @BeforeEach
    void preparar() {
        mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity()).build();
        admin = criar("Admin", "seg-admin@example.com", Papel.ADMIN);
        funcionario = criar("Funcionário", "seg-func@example.com", Papel.FUNCIONARIO);
        outro = criar("Outro funcionário", "seg-outro@example.com", Papel.FUNCIONARIO);
        tecnico = criar("Técnico", "seg-tec@example.com", Papel.TECNICO);
        outroTecnico = criar("Outro técnico", "seg-outro-tec@example.com", Papel.TECNICO);
        categoria = new Categoria();
        categoria.setNome("Segurança categoria");
        categoria.setDescricao("Categoria para segurança");
        categorias.save(categoria);
    }

    Usuario criar(String nome, String email, Papel papel) {
        return usuarios.save(new Usuario(null, nome, email, encoder.encode("Floresta!72"), papel));
    }

    RequestPostProcessor como(Usuario usuario) {
        return user(usuario.getEmail()).roles(usuario.getPapel().name());
    }

    Solicitacao abrir(Usuario usuario) {
        Solicitacao s = new Solicitacao();
        s.setDescricao("Pedido de " + usuario.getNome());
        s.setCategoria(categoria);
        s.setSolicitante(usuario);
        s.setStatus(StatusSolicitacao.ABERTA);
        return solicitacoes.saveAndFlush(s);
    }

    @Test
    void loginPublicoERecursosProtegidos() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Entre na sua conta")));
        mvc.perform(get("/solicitacoes")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        mvc.perform(get("/solicitacoes").header("HX-Request", "true"))
                .andExpect(status().isUnauthorized()).andExpect(header().string("HX-Redirect", "/login"));
    }

    @Test
    void autenticaComSenhaProtegidaERejeitaSenhaErrada() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("username", funcionario.getEmail())
                .param("password", "Floresta!72")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
        mvc.perform(post("/login").with(csrf()).param("username", funcionario.getEmail())
                .param("password", "incorreta")).andExpect(redirectedUrl("/login?erro"));
    }

    @Test
    void apenasAdminCadastraUsuariosEGerenciaCategorias() throws Exception {
        mvc.perform(get("/usuarios/novo").with(como(admin))).andExpect(status().isOk());
        mvc.perform(get("/usuarios/novo").with(como(funcionario))).andExpect(status().isForbidden());
        mvc.perform(get("/categorias").with(como(tecnico))).andExpect(status().isForbidden());
        mvc.perform(post("/usuarios").with(como(tecnico)).with(csrf())
                .param("nome", "Tentativa")).andExpect(status().isForbidden());
    }

    @Test
    void cadastroProtegeSenhaENormalizaEmail() throws Exception {
        mvc.perform(post("/usuarios").with(como(admin)).with(csrf())
                .param("nome", "Pessoa cadastrada").param("email", "NOVA-PESSOA@example.com")
                .param("senha", "Floresta!72").param("papel", "FUNCIONARIO"))
                .andExpect(redirectedUrl("/usuarios/novo"));
        Usuario salvo = usuarios.findByEmailIgnoreCase("nova-pessoa@example.com").orElseThrow();
        assertThat(salvo.getSenha()).isNotEqualTo("Floresta!72");
        assertThat(encoder.matches("Floresta!72", salvo.getSenha())).isTrue();
        assertThat(salvo.getEmail()).isEqualTo("nova-pessoa@example.com");
    }

    @Test
    void cadastroValidaSenhaPapelEEmailDuplicadoSemReexibirSenha() throws Exception {
        long antes = usuarios.count();
        mvc.perform(post("/usuarios").with(como(admin)).with(csrf())
                .param("nome", "Pessoa").param("email", "seg-admin@example.com")
                .param("senha", "Floresta!72").param("papel", "FUNCIONARIO"))
                .andExpect(model().attributeHasFieldErrors("usuarioCreateRequest", "email"))
                .andExpect(content().string(not(containsString("value=\"Floresta!72\""))));
        mvc.perform(post("/usuarios").with(como(admin)).with(csrf())
                .param("nome", "Pessoa").param("email", "pessoa@example.com").param("senha", "senha"))
                .andExpect(model().attributeHasFieldErrors("usuarioCreateRequest", "senha", "papel"));
        mvc.perform(post("/usuarios").with(como(admin)).with(csrf())
                .param("nome", "Pessoa").param("email", "pessoa@example.com")
                .param("senha", "Floresta!72").param("papel", "SUPERUSUARIO"))
                .andExpect(model().attributeHasFieldErrors("usuarioCreateRequest", "papel"));
        assertThat(usuarios.count()).isEqualTo(antes);
    }

    @Test
    void csrfObrigatorioNasMutacoesELogout() throws Exception {
        mvc.perform(post("/usuarios").with(como(admin))).andExpect(status().isForbidden());
        mvc.perform(post("/logout").with(como(funcionario))).andExpect(status().isForbidden());
        mvc.perform(post("/logout").with(como(funcionario)).with(csrf()))
                .andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void aberturaUsaFuncionarioDaSessaoMesmoComIdForjado() throws Exception {
        mvc.perform(post("/solicitacoes").with(como(funcionario)).with(csrf())
                .param("descricao", "Pedido autenticado").param("categoriaId", categoria.getId().toString())
                .param("solicitanteId", outro.getId().toString()))
                .andExpect(status().is3xxRedirection());
        Solicitacao salvo = solicitacoes.findAll().stream()
                .filter(s -> "Pedido autenticado".equals(s.getDescricao())).findFirst().orElseThrow();
        assertThat(salvo.getSolicitante().getId()).isEqualTo(funcionario.getId());
        mvc.perform(post("/solicitacoes").with(como(tecnico)).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void funcionarioAcessaSomenteSeusPedidos() throws Exception {
        Solicitacao minha = abrir(funcionario);
        Solicitacao outra = abrir(outro);
        mvc.perform(get("/solicitacoes").with(como(funcionario)))
                .andExpect(content().string(containsString(minha.getDescricao())))
                .andExpect(content().string(not(containsString(outra.getDescricao()))));
        mvc.perform(get("/solicitacoes/" + outra.getId()).with(como(funcionario)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/solicitacoes/" + outra.getId() + "/pesquisarautor").with(como(funcionario)))
                .andExpect(status().isForbidden());
    }

    @Test
    void atendimentoUsaTecnicoDaSessaoEConclusaoExigeResponsavel() throws Exception {
        Solicitacao s = abrir(funcionario);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/assumir").with(como(funcionario)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/solicitacoes/" + s.getId() + "/assumir").with(como(tecnico)).with(csrf())
                .param("tecnicoId", outroTecnico.getId().toString())).andExpect(status().is3xxRedirection());
        assertThat(s.getTecnicoResponsavel().getId()).isEqualTo(tecnico.getId());
        mvc.perform(post("/solicitacoes/" + s.getId() + "/concluir").with(como(outroTecnico)).with(csrf())
                .param("tecnicoId", tecnico.getId().toString())).andExpect(status().isOk());
        assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.EM_ANDAMENTO);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/concluir").with(como(tecnico)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.CONCLUIDA);
    }

    @Test
    void cancelamentoEComentarioNaoAceitamIdentidadeForjada() throws Exception {
        Solicitacao s = abrir(funcionario);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/cancelar").with(como(outro)).with(csrf())
                .param("solicitanteId", funcionario.getId().toString())).andExpect(status().isForbidden());
        mvc.perform(post("/solicitacoes/" + s.getId() + "/comentarios").with(como(tecnico)).with(csrf())
                .param("autorId", funcionario.getId().toString()).param("conteudo", "Tentativa de falsificação"))
                .andExpect(status().isOk());
        assertThat(comentarios.findBySolicitacaoId(s.getId(), org.springframework.data.domain.Pageable.unpaged())).isEmpty();
        mvc.perform(post("/solicitacoes/" + s.getId() + "/comentarios").with(como(funcionario)).with(csrf())
                .param("autorId", tecnico.getId().toString()).param("conteudo", "Comentário autenticado"))
                .andExpect(status().is3xxRedirection());
        var comentario = comentarios.findBySolicitacaoId(s.getId(), org.springframework.data.domain.Pageable.unpaged()).getContent().getFirst();
        assertThat(comentario.getAutor().getId()).isEqualTo(funcionario.getId());
    }
    @Test
    void csrfDeRespostaPodeSerUsadoPeloHtmx() throws Exception {
        var inicial = mvc.perform(get("/solicitacoes/nova").with(como(funcionario))).andReturn();
        String token = inicial.getResponse().getHeader("X-CSRF-TOKEN");
        assertThat(token).isNotBlank();
        mvc.perform(post("/solicitacoes").with(como(funcionario))
                .session((org.springframework.mock.web.MockHttpSession) inicial.getRequest().getSession())
                .header("X-CSRF-TOKEN", token).header("HX-Request", "true")
                .param("descricao", "Pedido via htmx com CSRF real")
                .param("categoriaId", categoria.getId().toString()))
                .andExpect(status().isOk()).andExpect(header().exists("HX-Location"));
    }

    @Test
    void loginAceitaTokenRealECriaSessaoAutenticada() throws Exception {
        var pagina = mvc.perform(get("/login")).andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) pagina.getRequest().getSession();
        mvc.perform(post("/login").session(session)
                .header("X-CSRF-TOKEN", pagina.getResponse().getHeader("X-CSRF-TOKEN"))
                .param("username", funcionario.getEmail()).param("password", "Floresta!72"))
                .andExpect(redirectedUrl("/"));
        mvc.perform(get("/solicitacoes").session(session)).andExpect(status().isOk());
    }

    @Test
    void converteSenhasAntigasUmaUnicaVez() {
        Usuario antigo = usuarios.save(new Usuario(null, "Conta antiga", "seg-antiga@example.com", "Senha!Antiga72", Papel.FUNCIONARIO));
        var atualizacao = new com.quadrosolicitacoes.core.security.AtualizacaoSenhas(usuarios, encoder);
        atualizacao.run();
        String hash = antigo.getSenha();
        assertThat(hash).startsWith("{argon2}");
        assertThat(encoder.matches("Senha!Antiga72", hash)).isTrue();
        atualizacao.run();
        assertThat(antigo.getSenha()).isEqualTo(hash);
    }

    void iniciar(Solicitacao s) throws Exception {
        mvc.perform(post("/solicitacoes/" + s.getId() + "/assumir").with(como(tecnico)).with(csrf()))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void tecnicoRecusaPedidoComJustificativaNoHistorico() throws Exception {
        Solicitacao s = abrir(funcionario);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/recusar").with(como(tecnico)).with(csrf())
                .param("justificativa", "Pedido fora da área de atendimento"))
                .andExpect(status().is3xxRedirection());
        assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.RECUSADA);
        assertThat(s.getTecnicoResponsavel().getId()).isEqualTo(tecnico.getId());
        var historico = comentarios.findBySolicitacaoId(s.getId(), org.springframework.data.domain.Pageable.unpaged());
        assertThat(historico.getContent()).hasSize(1);
        assertThat(historico.getContent().getFirst().getConteudo()).contains("Pedido fora da área de atendimento");
        mvc.perform(get("/solicitacoes/" + s.getId()).with(como(funcionario)))
                .andExpect(content().string(containsString("Recusada")))
                .andExpect(content().string(not(containsString("class=\"comment-form\""))));
        mvc.perform(post("/solicitacoes/" + s.getId() + "/comentarios").with(como(funcionario)).with(csrf())
                .param("conteudo", "Tentativa após encerramento"))
                .andExpect(status().isOk());
        assertThat(comentarios.findBySolicitacaoId(s.getId(), org.springframework.data.domain.Pageable.unpaged()).getTotalElements()).isEqualTo(1);
    }

    @Test
    void pendenciaPermiteConversaDosDoisLadosERetomada() throws Exception {
        Solicitacao s = abrir(funcionario);
        iniciar(s);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/pendente").with(como(tecnico)).with(csrf())
                .param("justificativa", "Qual a mensagem exibida no computador?"))
                .andExpect(status().is3xxRedirection());
        assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.PENDENTE);
        mvc.perform(get("/solicitacoes/" + s.getId()).with(como(funcionario)))
                .andExpect(content().string(containsString("class=\"comment-form\"")))
                .andExpect(content().string(containsString("Qual a mensagem exibida no computador?")));
        mvc.perform(post("/solicitacoes/" + s.getId() + "/comentarios").with(como(funcionario)).with(csrf())
                .param("conteudo", "Aparece falha de conexão. Preciso reiniciar?"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/solicitacoes/" + s.getId() + "/comentarios").with(como(tecnico)).with(csrf())
                .param("conteudo", "Pode reiniciar e me informar o resultado."))
                .andExpect(status().is3xxRedirection());
        assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.PENDENTE);
        assertThat(comentarios.findBySolicitacaoId(s.getId(), org.springframework.data.domain.Pageable.unpaged()).getTotalElements()).isEqualTo(3);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/retomar").with(como(tecnico)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.EM_ANDAMENTO);
    }

    @Test
    void novasAcoesExigemPapelTecnicoECsrf() throws Exception {
        Solicitacao s = abrir(funcionario);
        for (String acao : new String[]{"pendente", "recusar", "retomar"}) {
            mvc.perform(post("/solicitacoes/" + s.getId() + "/" + acao).with(como(funcionario)).with(csrf())
                    .param("justificativa", "Tentativa"))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/solicitacoes/" + s.getId() + "/" + acao).with(como(tecnico)))
                    .andExpect(status().isForbidden());
        }
        assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.ABERTA);
    }

    @Test
    void outroTecnicoNaoPodeAlterarAtendimentoPendente() throws Exception {
        Solicitacao s = abrir(funcionario);
        iniciar(s);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/pendente").with(como(outroTecnico)).with(csrf())
                .param("justificativa", "Tentativa de outro técnico"))
                .andExpect(status().isOk());
        assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.EM_ANDAMENTO);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/pendente").with(como(tecnico)).with(csrf())
                .param("justificativa", "Informe o número do equipamento"))
                .andExpect(status().is3xxRedirection());
        for (String acao : new String[]{"retomar", "recusar"}) {
            mvc.perform(post("/solicitacoes/" + s.getId() + "/" + acao).with(como(outroTecnico)).with(csrf())
                    .param("justificativa", "Tentativa"))
                    .andExpect(status().isOk());
            assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.PENDENTE);
        }
        mvc.perform(post("/solicitacoes/" + s.getId() + "/comentarios").with(como(outroTecnico)).with(csrf())
                .param("conteudo", "Não sou participante"))
                .andExpect(status().isOk());
        assertThat(comentarios.findBySolicitacaoId(s.getId(), org.springframework.data.domain.Pageable.unpaged()).getTotalElements()).isEqualTo(1);
    }

    @Test
    void justificativaObrigatoriaELimitadaSemAlterarSituacao() throws Exception {
        Solicitacao s = abrir(funcionario);
        iniciar(s);
        for (String acao : new String[]{"pendente", "recusar"}) {
            for (String texto : new String[]{" ", "x".repeat(5001)}) {
                mvc.perform(post("/solicitacoes/" + s.getId() + "/" + acao).with(como(tecnico)).with(csrf())
                        .param("justificativa", texto))
                        .andExpect(model().attributeHasFieldErrors("solicitacaoJustificativaRequest", "justificativa"));
            }
        }
        assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.EM_ANDAMENTO);
        assertThat(comentarios.findBySolicitacaoId(s.getId(), org.springframework.data.domain.Pageable.unpaged()).getTotalElements()).isZero();
    }

    @Test
    void pendentePrecisaSerRetomadaAntesDeConcluirEEncerradaNaoMuda() throws Exception {
        Solicitacao s = abrir(funcionario);
        iniciar(s);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/pendente").with(como(tecnico)).with(csrf())
                .param("justificativa", "Qual o setor?"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/solicitacoes/" + s.getId() + "/concluir").with(como(tecnico)).with(csrf()))
                .andExpect(status().isOk());
        assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.PENDENTE);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/recusar").with(como(tecnico)).with(csrf())
                .param("justificativa", "Não pertence ao atendimento"))
                .andExpect(status().is3xxRedirection());
        for (String acao : new String[]{"pendente", "retomar", "recusar"}) {
            mvc.perform(post("/solicitacoes/" + s.getId() + "/" + acao).with(como(tecnico)).with(csrf())
                    .param("justificativa", "Nova alteração"))
                    .andExpect(status().isOk());
            assertThat(s.getStatus()).isEqualTo(StatusSolicitacao.RECUSADA);
        }
    }

    @Test
    void notificacaoSomeAoVisualizarEVoltaComRespostaDaOutraPessoa() throws Exception {
        Solicitacao s = abrir(funcionario);
        iniciar(s);
        mvc.perform(post("/solicitacoes/" + s.getId() + "/pendente").with(como(tecnico)).with(csrf())
                .param("justificativa", "Qual a mensagem de erro?"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/layout/pendentes").with(como(funcionario)))
                .andExpect(model().attribute("totalPendentes", 1L));
        mvc.perform(get("/solicitacoes").with(como(funcionario)))
                .andExpect(content().string(containsString("request-pending")))
                .andExpect(model().attribute("totalPendentes", 1L));
        mvc.perform(get("/solicitacoes/" + s.getId()).with(como(funcionario)).header("HX-Request", "true"))
                .andExpect(model().attribute("totalPendentes", 0L))
                .andExpect(header().string("HX-Trigger", "atualizarPendentes"));
        mvc.perform(get("/layout/pendentes").with(como(funcionario)))
                .andExpect(model().attribute("totalPendentes", 0L));
        mvc.perform(post("/solicitacoes/" + s.getId() + "/comentarios").with(como(funcionario)).with(csrf())
                .param("conteudo", "Aparece falha de conexão"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/layout/pendentes").with(como(tecnico)))
                .andExpect(model().attribute("totalPendentes", 1L));
        mvc.perform(get("/layout/pendentes").with(como(outroTecnico)))
                .andExpect(model().attribute("totalPendentes", 0L));
        mvc.perform(get("/solicitacoes/" + s.getId()).with(como(outroTecnico))).andExpect(status().isOk());
        mvc.perform(get("/layout/pendentes").with(como(tecnico)))
                .andExpect(model().attribute("totalPendentes", 1L));
        mvc.perform(get("/solicitacoes/" + s.getId()).with(como(tecnico)))
                .andExpect(model().attribute("totalPendentes", 0L));
        mvc.perform(post("/solicitacoes/" + s.getId() + "/comentarios").with(como(tecnico)).with(csrf())
                .param("conteudo", "Verifique o cabo de rede"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/layout/pendentes").with(como(funcionario)))
                .andExpect(model().attribute("totalPendentes", 1L));
    }

    @Test
    void inicioPreservaHeroEDoisContadoresParaTecnicoESemAtalhosParaAdmin() throws Exception {
        var paginaTecnico = mvc.perform(get("/").with(como(tecnico))).andExpect(status().isOk())
                .andExpect(content().string(containsString("class=\"welcome\"")))
                .andExpect(content().string(not(containsString("Por onde você quer começar?"))))
                .andReturn().getResponse().getContentAsString();
        assertThat(paginaTecnico.split("class=\"stat-card\"", -1).length - 1).isEqualTo(2);
        mvc.perform(get("/").with(como(admin))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Por onde você quer começar?"))));
        mvc.perform(get("/").with(como(funcionario))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Por onde você quer começar?")));
    }

}
