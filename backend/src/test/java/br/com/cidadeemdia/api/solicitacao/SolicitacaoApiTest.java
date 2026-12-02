package br.com.cidadeemdia.api.solicitacao;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import br.com.cidadeemdia.api.RelogioAjustavel;
import br.com.cidadeemdia.api.TesteConfig;

@SpringBootTest
@ActiveProfiles("test")
@Import(TesteConfig.class)
class SolicitacaoApiTest {

	private static final String VALIDA = """
			{"categoryId":"buracos-vias","address":"Rua das Flores, 10","description":"Buraco grande na pista central."}
			""";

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
		// 23:30:00.123 de 02/12/2026 em São Paulo (UTC-3); nanossegundos devem ser descartados.
		relogio.ajustar("2026-12-03T02:30:00.123456789Z");
	}

	private ResultActions criar(String json) throws Exception {
		return mvc.perform(post("/api/solicitacoes").contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions historico(String protocolo, String json) throws Exception {
		return mvc.perform(post("/api/admin/solicitacoes/{p}/historico", protocolo)
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private void inserirProtocoloDireto(String protocolo) {
		jdbc.update("""
				INSERT INTO solicitacao (protocolo, id_categoria, id_status_atual, endereco, descricao, data_abertura)
				SELECT ?, c.id_categoria, s.id_status, 'Rua Teste, 1', 'Descrição de teste', CURRENT_TIMESTAMP
				FROM categoria c, status_solicitacao s
				WHERE c.codigo = 'sinalizacao' AND s.codigo = 'recebida'
				""", protocolo);
	}

	@Nested
	class Cadastro {

		@Test
		void criaComStatusRecebidaProtocoloDataETimelineNoContratoDoFrontend() throws Exception {
			criar(VALIDA)
					.andExpect(status().isCreated())
					.andExpect(header().string("Location", "/api/solicitacoes/HGV-2026-00001"))
					.andExpect(jsonPath("$.id").value("HGV-2026-00001"))
					.andExpect(jsonPath("$.protocol").value("HGV-2026-00001"))
					.andExpect(jsonPath("$.categoryId").value("buracos-vias"))
					.andExpect(jsonPath("$.status").value("recebida"))
					.andExpect(jsonPath("$.date").value("2026-12-02"))
					.andExpect(jsonPath("$.timeline", hasSize(1)))
					.andExpect(jsonPath("$.timeline[0].status").value("recebida"))
					.andExpect(jsonPath("$.timeline[0].occurredAt").value("2026-12-03T02:30:00.123Z"));
		}

		@Test
		void omiteCamposOpcionaisAusentesEmVezDeEnviarNull() throws Exception {
			criar(VALIDA)
					.andExpect(status().isCreated())
					.andExpect(jsonPath("$.reference").doesNotExist())
					.andExpect(jsonPath("$.timeline[0].note").doesNotExist())
					.andExpect(content().string(not(containsString("null"))));

			mvc.perform(get("/api/admin/solicitacoes/HGV-2026-00001"))
					.andExpect(jsonPath("$.name").doesNotExist())
					.andExpect(jsonPath("$.email").doesNotExist())
					.andExpect(content().string(not(containsString("null"))));
		}

		@Test
		void instanteComMilissegundosZeradosMantemTresCasas() throws Exception {
			relogio.ajustar("2026-12-02T15:00:00Z");
			criar(VALIDA).andExpect(jsonPath("$.timeline[0].occurredAt").value("2026-12-02T15:00:00.000Z"));
		}

		@Test
		void removeEspacosExternosEDescartaOpcionaisEmBranco() throws Exception {
			criar("""
					{"categoryId":" poda-arvores ","address":"  Rua dos Pinheiros, 210  ",
					 "description":"  Galhos sobre a fiação.  ","reference":"   ",
					 "name":"  Maria  ","email":"  maria@example.com "}
					""").andExpect(status().isCreated());

			mvc.perform(get("/api/admin/solicitacoes/HGV-2026-00001"))
					.andExpect(jsonPath("$.categoryId").value("poda-arvores"))
					.andExpect(jsonPath("$.address").value("Rua dos Pinheiros, 210"))
					.andExpect(jsonPath("$.description").value("Galhos sobre a fiação."))
					.andExpect(jsonPath("$.reference").doesNotExist())
					.andExpect(jsonPath("$.name").value("Maria"))
					.andExpect(jsonPath("$.email").value("maria@example.com"));
		}

		@Test
		void respostaDoCadastroNaoDevolveDadosPessoais() throws Exception {
			criar("""
					{"categoryId":"sinalizacao","address":"Rua A, 100","description":"Placa caída na esquina.",
					 "name":"Maria","email":"maria@example.com"}
					""")
					.andExpect(status().isCreated())
					.andExpect(jsonPath("$.name").doesNotExist())
					.andExpect(jsonPath("$.email").doesNotExist());
		}

		@Test
		void protocolosSaoSequenciaisNoAno() throws Exception {
			criar(VALIDA).andExpect(jsonPath("$.protocol").value("HGV-2026-00001"));
			criar(VALIDA).andExpect(jsonPath("$.protocol").value("HGV-2026-00002"));
		}

		@Test
		void sequenciaContinuaAPartirDoMaiorProtocoloDoAno() throws Exception {
			inserirProtocoloDireto("HGV-2026-00125");
			inserirProtocoloDireto("HGV-2025-00900");
			criar(VALIDA).andExpect(jsonPath("$.protocol").value("HGV-2026-00126"));
		}

		@Test
		void anoDoProtocoloEDataSeguemOFusoDeSaoPaulo() throws Exception {
			// Já é 2027 em UTC, mas ainda 31/12/2026 em São Paulo.
			relogio.ajustar("2027-01-01T02:59:59.999Z");
			criar(VALIDA)
					.andExpect(jsonPath("$.protocol").value("HGV-2026-00001"))
					.andExpect(jsonPath("$.date").value("2026-12-31"));

			relogio.ajustar("2027-01-01T03:00:00.000Z");
			criar(VALIDA)
					.andExpect(jsonPath("$.protocol").value("HGV-2027-00001"))
					.andExpect(jsonPath("$.date").value("2027-01-01"));
		}

		@Test
		void sequenciaEsgotadaRetornaConflito() throws Exception {
			inserirProtocoloDireto("HGV-2026-99999");
			criar(VALIDA)
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.code").value("protocol-exhausted"));
		}

		@Test
		void dadosInvalidosRetornamErrosPorCampoENaoPersistem() throws Exception {
			criar("{}")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("validation-failed"))
					.andExpect(jsonPath("$.fields.categoryId").value("Selecione uma categoria."))
					.andExpect(jsonPath("$.fields.address").value("Informe o endereço."))
					.andExpect(jsonPath("$.fields.description").value("Descreva o problema."));

			criar("""
					{"categoryId":"calcada-danificada","address":"Rua","description":"curta","email":"x@y"}
					""")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.fields.categoryId").value("Selecione uma categoria."))
					.andExpect(jsonPath("$.fields.address").value("Informe um endereço com pelo menos 5 caracteres."))
					.andExpect(jsonPath("$.fields.description").value("Descreva o problema com pelo menos 10 caracteres."))
					.andExpect(jsonPath("$.fields.email").value("E-mail inválido."));

			mvc.perform(get("/api/admin/solicitacoes")).andExpect(jsonPath("$", hasSize(0)));
		}

		@Test
		void jsonMalformadoOuCorpoNullRetornam400() throws Exception {
			criar("{categoryId:").andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("invalid-body"));
			criar("null").andExpect(status().isBadRequest());
		}
	}

	@Nested
	class Consulta {

		@Test
		void consultaPublicaPorProtocoloIgnoraCaixaEEspacosESemDadosPessoais() throws Exception {
			criar("""
					{"categoryId":"sinalizacao","address":"Rua A, 100","description":"Placa caída na esquina.",
					 "reference":"Esquina","name":"Maria","email":"maria@example.com"}
					""");

			mvc.perform(get("/api/solicitacoes/{p}", " hgv-2026-00001 "))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.protocol").value("HGV-2026-00001"))
					.andExpect(jsonPath("$.reference").value("Esquina"))
					.andExpect(jsonPath("$.name").doesNotExist())
					.andExpect(jsonPath("$.email").doesNotExist())
					.andExpect(content().string(not(containsString("maria"))));
		}

		@Test
		void consultaAdministrativaIncluiContato() throws Exception {
			criar("""
					{"categoryId":"sinalizacao","address":"Rua A, 100","description":"Placa caída na esquina.",
					 "name":"Maria","email":"maria@example.com"}
					""");

			mvc.perform(get("/api/admin/solicitacoes/HGV-2026-00001"))
					.andExpect(jsonPath("$.name").value("Maria"))
					.andExpect(jsonPath("$.email").value("maria@example.com"));
		}

		@Test
		void protocoloInexistenteOuMalformadoRetorna404() throws Exception {
			mvc.perform(get("/api/solicitacoes/HGV-2026-00999"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("not-found"))
					.andExpect(jsonPath("$.message").value(containsString("HGV-2026-00999")));
			mvc.perform(get("/api/solicitacoes/abc")).andExpect(status().isNotFound());
			mvc.perform(get("/api/admin/solicitacoes/HGV-2026-00999")).andExpect(status().isNotFound());
		}

		@Test
		void naoExisteListagemPublica() throws Exception {
			criar(VALIDA);
			mvc.perform(get("/api/solicitacoes")).andExpect(status().is4xxClientError());
		}

		@Test
		void listagemAdministrativaMantemOrdemDeInsercao() throws Exception {
			relogio.ajustar("2026-12-02T15:00:00.000Z");
			criar(VALIDA);
			relogio.ajustar("2026-11-01T15:00:00.000Z"); // data anterior, mas inserida depois
			criar(VALIDA);
			relogio.ajustar("2026-12-02T15:00:00.000Z");
			criar(VALIDA);

			mvc.perform(get("/api/admin/solicitacoes"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$", hasSize(3)))
					.andExpect(jsonPath("$[0].protocol").value("HGV-2026-00001"))
					.andExpect(jsonPath("$[1].protocol").value("HGV-2026-00002"))
					.andExpect(jsonPath("$[1].date").value("2026-11-01"))
					.andExpect(jsonPath("$[2].protocol").value("HGV-2026-00003"));
		}
	}

	@Nested
	class Historico {

		@BeforeEach
		void criarSolicitacao() throws Exception {
			criar(VALIDA).andExpect(status().isCreated());
		}

		@Test
		void acrescentaEventoEAtualizaStatusComObservacaoAparada() throws Exception {
			relogio.ajustar("2026-12-04T13:00:00.000Z");
			historico("HGV-2026-00001", """
					{"status":"analise","note":"  Vistoria agendada.  "}
					""")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.status").value("analise"))
					.andExpect(jsonPath("$.timeline", hasSize(2)))
					.andExpect(jsonPath("$.timeline[0].status").value("recebida"))
					.andExpect(jsonPath("$.timeline[1].status").value("analise"))
					.andExpect(jsonPath("$.timeline[1].note").value("Vistoria agendada."))
					.andExpect(jsonPath("$.timeline[1].occurredAt").value("2026-12-04T13:00:00.000Z"));

			// A consulta pública reflete a atualização administrativa.
			mvc.perform(get("/api/solicitacoes/HGV-2026-00001"))
					.andExpect(jsonPath("$.status").value("analise"))
					.andExpect(jsonPath("$.timeline", hasSize(2)));
		}

		@Test
		void mesmoStatusSemObservacaoNaoCriaEvento() throws Exception {
			historico("HGV-2026-00001", "{\"status\":\"recebida\"}")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.timeline", hasSize(1)));
			historico("HGV-2026-00001", "{\"status\":\"recebida\",\"note\":\"   \"}")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.timeline", hasSize(1)));
		}

		@Test
		void mesmoStatusComObservacaoCriaEventoRepetido() throws Exception {
			historico("HGV-2026-00001", "{\"status\":\"recebida\",\"note\":\"Aguardando equipe.\"}")
					.andExpect(jsonPath("$.timeline", hasSize(2)))
					.andExpect(jsonPath("$.timeline[1].status").value("recebida"))
					.andExpect(jsonPath("$.timeline[1].note").value("Aguardando equipe."));
		}

		@Test
		void regressaoERepeticaoPreservamEventosAnteriores() throws Exception {
			relogio.ajustar("2026-12-04T10:00:00.000Z");
			historico("HGV-2026-00001", "{\"status\":\"resolvida\"}");
			relogio.ajustar("2026-12-04T11:00:00.000Z");
			historico("HGV-2026-00001", "{\"status\":\"analise\",\"note\":\"Reaberta.\"}");
			relogio.ajustar("2026-12-04T12:00:00.000Z");
			historico("HGV-2026-00001", "{\"status\":\"resolvida\"}")
					.andExpect(jsonPath("$.status").value("resolvida"))
					.andExpect(jsonPath("$.timeline[*].status")
							.value(org.hamcrest.Matchers.contains("recebida", "resolvida", "analise", "resolvida")))
					.andExpect(jsonPath("$.timeline[2].note").value("Reaberta."))
					.andExpect(jsonPath("$.timeline[1].note").doesNotExist());
		}

		@Test
		void relogioRetrocedidoNaoQuebraAOrdemCronologica() throws Exception {
			relogio.ajustar("2026-12-01T00:00:00.000Z"); // antes do evento inicial
			historico("HGV-2026-00001", "{\"status\":\"analise\"}")
					.andExpect(jsonPath("$.timeline[1].occurredAt").value("2026-12-03T02:30:00.123Z"));
		}

		@Test
		void statusInvalidoRetornaErroDeValidacao() throws Exception {
			historico("HGV-2026-00001", "{\"status\":\"cancelada\"}")
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("validation-failed"))
					.andExpect(jsonPath("$.fields.status").value("Selecione um status válido."));
			historico("HGV-2026-00001", "{}").andExpect(status().isBadRequest());
		}

		@Test
		void protocoloInexistenteRetorna404() throws Exception {
			historico("HGV-2026-00777", "{\"status\":\"analise\"}")
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("not-found"));
		}

		@Test
		void atualizacaoNaoEstaDisponivelNaRotaPublica() throws Exception {
			mvc.perform(post("/api/solicitacoes/HGV-2026-00001/historico")
					.contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"analise\"}"))
					.andExpect(status().is4xxClientError());
			mvc.perform(get("/api/solicitacoes/HGV-2026-00001"))
					.andExpect(jsonPath("$.status").value("recebida"));
		}
	}
}
