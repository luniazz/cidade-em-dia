package br.com.cidadeemdia.api.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import br.com.cidadeemdia.api.RelogioAjustavel;
import br.com.cidadeemdia.api.TesteConfig;

/** Perfil dev com banco em memória próprio: a seed roda na inicialização, uma única vez. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:cidade-em-dia-dev-test;MODE=Oracle;DB_CLOSE_DELAY=-1")
@ActiveProfiles("dev")
@Import(TesteConfig.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SeedDevProfileTest {

	@Autowired
	private WebApplicationContext contexto;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private SeedSolicitacoesRunner runner;

	@Autowired
	private RelogioAjustavel relogio;

	private MockMvc mvc;

	@BeforeEach
	void preparar() {
		mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
	}

	/**
	 * Paridade com o frontend: os valores esperados foram calculados por
	 * deriveRequestAnalytics(seedRequests, referência) em src/domain/requestAnalytics.ts,
	 * executado com TZ=America/Sao_Paulo.
	 */
	@Test
	@Order(0)
	void indicadoresDaSeedSaoIguaisAosCalculadosPeloFrontend() throws Exception {
		String categorias = """
				[{"name":"Buracos em vias","value":32},{"name":"Iluminação pública","value":27},
				 {"name":"Descarte irregular de resíduos","value":18},{"name":"Poda de árvores","value":13},
				 {"name":"Sinalização","value":10}]""";

		relogio.ajustar("2026-08-29T15:00:00.000Z");
		mvc.perform(get("/api/indicadores"))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{"kpis":{"aguardandoAtendimento":19,"emAtendimento":60,"resolvidasNoMes":3,"totalSolicitacoes":100},
						 "categoryData":%s,
						 "weeklySeries":[{"day":"Dom","registradas":1,"resolvidas":0},{"day":"Seg","registradas":2,"resolvidas":0},
						   {"day":"Ter","registradas":1,"resolvidas":0},{"day":"Qua","registradas":0,"resolvidas":0},
						   {"day":"Qui","registradas":1,"resolvidas":0},{"day":"Sex","registradas":2,"resolvidas":1},
						   {"day":"Sáb","registradas":0,"resolvidas":1}]}
						""".formatted(categorias), JsonCompareMode.STRICT));

		relogio.ajustar("2026-09-04T15:00:00.000Z");
		mvc.perform(get("/api/indicadores"))
				.andExpect(content().json("""
						{"kpis":{"aguardandoAtendimento":19,"emAtendimento":60,"resolvidasNoMes":2,"totalSolicitacoes":100},
						 "categoryData":%s,
						 "weeklySeries":[{"day":"Sáb","registradas":0,"resolvidas":1},{"day":"Dom","registradas":0,"resolvidas":0},
						   {"day":"Seg","registradas":0,"resolvidas":0},{"day":"Ter","registradas":1,"resolvidas":0},
						   {"day":"Qua","registradas":0,"resolvidas":0},{"day":"Qui","registradas":0,"resolvidas":0},
						   {"day":"Sex","registradas":0,"resolvidas":0}]}
						""".formatted(categorias), JsonCompareMode.STRICT));
	}

	@Test
	@Order(1)
	void aplicaCemSolicitacoesNaInicializacaoENaoReaplica() {
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solicitacao", Integer.class)).isEqualTo(100);
		assertThat(runner.aplicarSeAVazia()).isFalse();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solicitacao", Integer.class)).isEqualTo(100);
	}

	@Test
	@Order(2)
	void listagemSegueAOrdemDaSeedDoFrontend() throws Exception {
		mvc.perform(get("/api/admin/solicitacoes"))
				.andExpect(jsonPath("$", hasSize(100)))
				.andExpect(jsonPath("$[0].protocol").value("HGV-2026-00001"))
				.andExpect(jsonPath("$[0].date").value("2026-01-01"))
				.andExpect(jsonPath("$[0].timeline[1].occurredAt").value("2026-01-01T12:00:00.000Z"))
				.andExpect(jsonPath("$[31].protocol").value("HGV-2026-00125"))
				.andExpect(jsonPath("$[99].protocol").value("HGV-2026-00122"));
	}

	@Test
	@Order(3)
	void registroDemonstrativoPreservaDatasNotasEContato() throws Exception {
		mvc.perform(get("/api/admin/solicitacoes/HGV-2026-00124"))
				.andExpect(jsonPath("$.date").value("2026-08-27"))
				.andExpect(jsonPath("$.status").value("programada"))
				.andExpect(jsonPath("$.name").value("Carlos Eduardo Oliveira"))
				.andExpect(jsonPath("$.timeline[0].occurredAt").value("2026-08-27T23:05:00.000Z"))
				.andExpect(jsonPath("$.timeline[2].note").value("Manutenção agendada."))
				.andExpect(jsonPath("$.photo").doesNotExist())
				.andExpect(jsonPath("$.adminNote").doesNotExist());

		mvc.perform(get("/api/solicitacoes/HGV-2026-00124"))
				.andExpect(jsonPath("$.name").doesNotExist())
				.andExpect(jsonPath("$.email").doesNotExist());
	}

	@Test
	@Order(4)
	void novoCadastroContinuaASequenciaDaSeed() throws Exception {
		relogio.ajustar("2026-12-02T15:00:00.000Z");
		mvc.perform(post("/api/solicitacoes").contentType(MediaType.APPLICATION_JSON).content("""
				{"categoryId":"sinalizacao","address":"Rua Nova, 1","description":"Placa ausente no cruzamento."}
				"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.protocol").value("HGV-2026-00126"));
	}
}
