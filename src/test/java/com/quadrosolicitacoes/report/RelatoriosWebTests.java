package com.quadrosolicitacoes.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.file.Files;
import java.nio.file.Path;
import javax.sql.DataSource;
import com.quadrosolicitacoes.core.report.JaspersoftUtil;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.quadrosolicitacoes.categoria.Categoria;
import com.quadrosolicitacoes.categoria.CategoriaRepository;
import com.quadrosolicitacoes.comentario.Comentario;
import com.quadrosolicitacoes.comentario.ComentarioRepository;
import com.quadrosolicitacoes.solicitacao.Solicitacao;
import com.quadrosolicitacoes.solicitacao.SolicitacaoRepository;
import com.quadrosolicitacoes.solicitacao.StatusSolicitacao;
import com.quadrosolicitacoes.usuario.Papel;
import com.quadrosolicitacoes.usuario.Usuario;
import com.quadrosolicitacoes.usuario.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = "spring.profiles.active=test")
@Transactional
class RelatoriosWebTests {
    @TestConfiguration(proxyBeanMethods = false)
    static class Configuracao {
        @Bean
        @Primary
        JaspersoftUtil relatoriosNaTransacaoDoTeste(DataSource dataSource) {
            return new JaspersoftUtil(new TransactionAwareDataSourceProxy(dataSource));
        }
    }

    @Autowired WebApplicationContext context;
    @Autowired UsuarioRepository usuarios;
    @Autowired CategoriaRepository categorias;
    @Autowired SolicitacaoRepository solicitacoes;
    @Autowired ComentarioRepository comentarios;
    @Autowired EntityManager entityManager;
    MockMvc mvc;
    Usuario funcionario, outro, admin, tecnico;
    Categoria categoria;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        funcionario = criarUsuario("João da Conceição", "rel-joao@example.com", Papel.FUNCIONARIO);
        outro = criarUsuario("Outra funcionária", "rel-outra@example.com", Papel.FUNCIONARIO);
        admin = criarUsuario("Administrador", "rel-admin@example.com", Papel.ADMIN);
        tecnico = criarUsuario("Técnica Márcia", "rel-tecnica@example.com", Papel.TECNICO);
        categoria = new Categoria();
        categoria.setNome("Manutenção de equipamentos");
        categorias.save(categoria);
    }

    Usuario criarUsuario(String nome, String email, Papel papel) {
        return usuarios.save(new Usuario(null, nome, email, "{argon2}senha-nao-utilizada", papel));
    }

    RequestPostProcessor como(Usuario usuario) {
        return user(usuario.getEmail()).roles(usuario.getPapel().name());
    }

    Solicitacao abrir(Usuario solicitante, String descricao, StatusSolicitacao status) {
        var solicitacao = new Solicitacao();
        solicitacao.setSolicitante(solicitante);
        solicitacao.setDescricao(descricao);
        solicitacao.setCategoria(categoria);
        solicitacao.setStatus(status);
        return solicitacoes.save(solicitacao);
    }

    byte[] gerar(Usuario acesso, Long funcionarioId) throws Exception {
        entityManager.flush();
        return mvc.perform(get("/relatorios/solicitacoes").param("funcionarioId", funcionarioId.toString()).with(como(acesso)))
                .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=SolicitacoesFuncionario-" + funcionarioId + ".pdf"))
                .andReturn().getResponse().getContentAsByteArray();
    }

    String texto(byte[] pdf) throws Exception {
        try (var reader = new PdfReader(pdf)) {
            var extractor = new PdfTextExtractor(reader);
            var texto = new StringBuilder();
            for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
                texto.append(extractor.getTextFromPage(pagina)).append('\n');
            }
            return texto.toString();
        }
    }

    @Test
    void formularioRespeitaPapeisEFuncionaComHtmx() throws Exception {
        mvc.perform(get("/relatorios").with(como(admin))).andExpect(status().isOk())
                .andExpect(content().string(containsString("João da Conceição")))
                .andExpect(content().string(containsString("Outra funcionária")));
        mvc.perform(get("/relatorios").with(como(tecnico))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Outra funcionária")));
        mvc.perform(get("/relatorios").with(como(funcionario))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Outra funcionária"))))
                .andExpect(content().string(containsString("Baixar PDF")));
        mvc.perform(get("/relatorios").with(como(funcionario)).header("HX-Request", "true"))
                .andExpect(status().isOk()).andExpect(content().string(not(containsString("<head>"))));
    }

    @Test
    void exigeLoginParaFormularioEPdf() throws Exception {
        mvc.perform(get("/relatorios")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/relatorios/solicitacoes").param("funcionarioId", funcionario.getId().toString()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @Test
    void pdfContemSomentePedidosDoFuncionarioEComentariosDeCadaPedido() throws Exception {
        var primeiro = abrir(funcionario, "Impressora não está funcionando.", StatusSolicitacao.CONCLUIDA);
        primeiro.setTecnicoResponsavel(tecnico);
        comentarios.save(new Comentario("Primeiro comentário: verificação da conexão.", funcionario, primeiro));
        comentarios.save(new Comentario("Segundo comentário: manutenção concluída.", tecnico, primeiro));
        var segundo = abrir(funcionario, "Computador aguardando avaliação.", StatusSolicitacao.ABERTA);
        var alheio = abrir(outro, "PEDIDO PRIVADO DE OUTRO FUNCIONÁRIO", StatusSolicitacao.PENDENTE);
        comentarios.save(new Comentario("COMENTÁRIO PRIVADO DE OUTRA PESSOA", outro, alheio));

        byte[] pdf = gerar(funcionario, funcionario.getId());
        String conteudo = texto(pdf);
        assertThat(conteudo).contains("João da Conceição", funcionario.getEmail(), "Manutenção de equipamentos",
                "Impressora não está funcionando.", "Concluída", "Técnica Márcia", "Não atribuído",
                "Primeiro comentário: verificação da conexão.", "Segundo comentário: manutenção concluída.",
                "Nenhum comentário nesta solicitação.", "Total de solicitações: 2");
        assertThat(conteudo).doesNotContain("PEDIDO PRIVADO", "COMENTÁRIO PRIVADO", outro.getEmail(), "senha-nao-utilizada");
        assertThat(conteudo.indexOf("Solicitação #" + segundo.getId())).isLessThan(conteudo.indexOf("Solicitação #" + primeiro.getId()));
        assertThat(conteudo.indexOf("Nenhum comentário")).isLessThan(conteudo.indexOf("Solicitação #" + primeiro.getId()));
        assertThat(conteudo.indexOf("Primeiro comentário")).isLessThan(conteudo.indexOf("Segundo comentário"));
        Files.write(Path.of("target/relatorio-exemplo.pdf"), pdf);
    }

    @Test
    void administradorETecnicoPodemGerarRelatorioDoFuncionario() throws Exception {
        abrir(funcionario, "Solicitação para consulta da equipe.", StatusSolicitacao.RECUSADA);
        assertThat(texto(gerar(admin, funcionario.getId()))).contains("Solicitação para consulta da equipe.", "Recusada");
        assertThat(texto(gerar(tecnico, funcionario.getId()))).contains("Solicitação para consulta da equipe.");
    }

    @Test
    void funcionarioNaoPodeGerarRelatorioAlheioMesmoForjandoIdentificador() throws Exception {
        mvc.perform(get("/relatorios/solicitacoes").param("funcionarioId", outro.getId().toString()).with(como(funcionario)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/relatorios/solicitacoes").param("funcionarioId", "9223372036854775807").with(como(funcionario)))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejeitaParametrosAusentesInvalidosEUsuarioQueNaoEFuncionario() throws Exception {
        mvc.perform(get("/relatorios/solicitacoes").with(como(admin))).andExpect(status().isBadRequest());
        for (String valor : new String[]{"0", "-1", "abc", "1 OR 1=1", "9223372036854775808"}) {
            mvc.perform(get("/relatorios/solicitacoes").param("funcionarioId", valor).with(como(admin)))
                    .andExpect(status().isBadRequest());
        }
        for (Long id : new Long[]{tecnico.getId(), admin.getId(), Long.MAX_VALUE}) {
            mvc.perform(get("/relatorios/solicitacoes").param("funcionarioId", id.toString()).with(como(admin)))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void funcionarioSemPedidosRecebePdfComIdentificacaoEMensagem() throws Exception {
        assertThat(texto(gerar(funcionario, funcionario.getId())))
                .contains("João da Conceição", funcionario.getEmail(), "Nenhuma solicitação encontrada para este funcionário.");
    }

    @Test
    void textosLongosEMuitosComentariosContinuamNasPaginasSeguintes() throws Exception {
        String descricao = "Descrição detalhada da solicitação com acentuação. ".repeat(95) + "FIM_DA_DESCRICAO";
        var pedido = abrir(funcionario, descricao, StatusSolicitacao.PENDENTE);
        pedido.setTecnicoResponsavel(tecnico);
        String mensagem = "Informação complementar para análise do equipamento. ".repeat(90) + "FIM_DO_COMENTARIO_LONGO";
        comentarios.save(new Comentario(mensagem, funcionario, pedido));
        for (int i = 1; i <= 12; i++) {
            comentarios.save(new Comentario("Mensagem de acompanhamento número " + i + ".", tecnico, pedido));
        }
        byte[] pdf = gerar(funcionario, funcionario.getId());
        try (var reader = new PdfReader(pdf)) {
            assertThat(reader.getNumberOfPages()).isGreaterThan(1);
        }
        String conteudo = texto(pdf);
        assertThat(conteudo).contains("FIM_DA_DESCRICAO", "FIM_DO_COMENTARIO_LONGO", "Pendente", "Total de solicitações: 1");
        for (int i = 1; i <= 12; i++) {
            assertThat(conteudo).contains("Mensagem de acompanhamento número " + i + ".");
        }
        Files.write(Path.of("target/relatorio-texto-longo.pdf"), pdf);
    }
}
