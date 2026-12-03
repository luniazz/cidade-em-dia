package br.com.cidadeemdia.api.indicadores;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import br.com.cidadeemdia.api.RelogioAjustavel;
import br.com.cidadeemdia.api.TesteConfig;

@SpringBootTest
@ActiveProfiles("test")
@Import(TesteConfig.class)
class IndicadoresApiTest {

	@Autowired
	private WebApplicationContext contexto;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private RelogioAjustavel relogio;

	private MockMvc mvc;

	@BeforeEach
	void preparar() {
		mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
		jdbc.update("DELETE FROM anexo");
		jdbc.update("DELETE FROM historico_status");
		jdbc.update("DELETE FROM solicitacao");
	}

	private void criar(String categoria, String nome, String email) throws Exception {
		mvc.perform(post("/api/solicitacoes").contentType(MediaType.APPLICATION_JSON).content("""
				{"categoryId":"%s","address":"Rua Sigilosa, 77","description":"Descrição suficiente aqui.",
				 "name":"%s","email":"%s"}
				""".formatted(categoria, nome, email)))
				.andExpect(status().isCreated());
	}

	private void historico(String protocolo, String statusCodigo) throws Exception {
		mvc.perform(post("/api/admin/solicitacoes/{p}/historico", protocolo)
				.contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + statusCodigo + "\"}"))
				.andExpect(status().isOk());
	}

	@Test
	void baseVaziaTemZerosCincoCategoriasESeteDiasTerminandoHoje() throws Exception {
		relogio.ajustar("2026-12-02T15:00:00.000Z"); // quarta-feira em São Paulo
		mvc.perform(get("/api/indicadores"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.kpis.aguardandoAtendimento").value(0))
				.andExpect(jsonPath("$.kpis.emAtendimento").value(0))
				.andExpect(jsonPath("$.kpis.resolvidasNoMes").value(0))
				.andExpect(jsonPath("$.kpis.totalSolicitacoes").value(0))
				.andExpect(jsonPath("$.categoryData[*].name").value(contains(
						"Buracos em vias", "Iluminação pública", "Descarte irregular de resíduos",
						"Poda de árvores", "Sinalização")))
				.andExpect(jsonPath("$.categoryData[*].value").value(contains(0, 0, 0, 0, 0)))
				.andExpect(jsonPath("$.weeklySeries[*].day").value(contains(
						"Qui", "Sex", "Sáb", "Dom", "Seg", "Ter", "Qua")));
	}

	@Test
	void contaStatusCategoriasEDiasComAsRegrasDoFrontend() throws Exception {
		relogio.ajustar("2026-12-01T15:00:00.000Z");
		criar("buracos-vias", "Ana", "ana@example.com");        // 00001
		criar("buracos-vias", "Bia", "bia@example.com");        // 00002
		criar("sinalizacao", "Caio", "caio@example.com");       // 00003

		relogio.ajustar("2026-12-02T12:00:00.000Z");
		historico("HGV-2026-00002", "analise");
		historico("HGV-2026-00003", "resolvida");
		// Regressão seguida de nova resolução no mesmo dia: conta uma vez.
		historico("HGV-2026-00003", "execucao");
		historico("HGV-2026-00003", "resolvida");

		mvc.perform(get("/api/indicadores"))
				.andExpect(jsonPath("$.kpis.aguardandoAtendimento").value(1))
				.andExpect(jsonPath("$.kpis.emAtendimento").value(1))
				.andExpect(jsonPath("$.kpis.resolvidasNoMes").value(1))
				.andExpect(jsonPath("$.kpis.totalSolicitacoes").value(3))
				.andExpect(jsonPath("$.categoryData[0].value").value(2))
				.andExpect(jsonPath("$.categoryData[4].value").value(1))
				.andExpect(jsonPath("$.weeklySeries", hasSize(7)))
				// Penúltimo dia (01/12): três registradas; último (02/12): uma resolvida.
				.andExpect(jsonPath("$.weeklySeries[5].registradas").value(3))
				.andExpect(jsonPath("$.weeklySeries[6].registradas").value(0))
				.andExpect(jsonPath("$.weeklySeries[6].resolvidas").value(1));
	}

	@Test
	void diaEMesSaoCivisEmSaoPaulo() throws Exception {
		// 23:30 de 30/11 em São Paulo, embora já seja 01/12 em UTC.
		relogio.ajustar("2026-12-01T02:30:00.000Z");
		criar("poda-arvores", "Ana", "ana@example.com");
		historico("HGV-2026-00001", "resolvida");

		relogio.ajustar("2026-12-01T15:00:00.000Z");
		mvc.perform(get("/api/indicadores"))
				// Resolvida em novembro (horário de São Paulo): não conta em dezembro.
				.andExpect(jsonPath("$.kpis.resolvidasNoMes").value(0))
				.andExpect(jsonPath("$.weeklySeries[5].registradas").value(1))
				.andExpect(jsonPath("$.weeklySeries[5].resolvidas").value(1))
				.andExpect(jsonPath("$.weeklySeries[6].registradas").value(0));
	}

	@Test
	void naoExpoeDadosPessoaisNemSolicitacoes() throws Exception {
		criar("sinalizacao", "Maria Sigilosa", "maria.sigilosa@example.com");
		mvc.perform(get("/api/indicadores"))
				.andExpect(content().string(not(containsString("Maria"))))
				.andExpect(content().string(not(containsString("@"))))
				.andExpect(content().string(not(containsString("HGV-"))))
				.andExpect(content().string(not(containsString("Sigilosa"))));
	}
}
