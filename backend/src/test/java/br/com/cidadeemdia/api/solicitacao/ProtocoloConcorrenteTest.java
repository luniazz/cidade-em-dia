package br.com.cidadeemdia.api.solicitacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.mockito.stubbing.Answer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import br.com.cidadeemdia.api.TesteConfig;

/**
 * Nova tentativa quando dois cadastros disputam o mesmo protocolo.
 *
 * A concorrência é simulada de forma determinística: o repositório real é
 * envolvido por um spy, e a consulta do maior protocolo do ano devolve um
 * valor desatualizado — exatamente o que acontece quando outro cadastro grava
 * entre a leitura e a escrita. O banco real rejeita o protocolo repetido pela
 * restrição UNIQUE, e o serviço precisa recalcular a sequência.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TesteConfig.class)
class ProtocoloConcorrenteTest {

	private static final String VALIDA = """
			{"categoryId":"buracos-vias","address":"Rua das Flores, 10","description":"Buraco grande na pista central."}
			""";

	@Autowired
	private WebApplicationContext contexto;

	@Autowired
	private JdbcTemplate jdbc;

	@MockitoSpyBean
	private SolicitacaoRepository repositorio;

	private MockMvc mvc;

	@BeforeEach
	void preparar() {
		mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
		jdbc.update("DELETE FROM anexo");
		jdbc.update("DELETE FROM historico_status");
		jdbc.update("DELETE FROM solicitacao");
	}

	@AfterEach
	void restaurar() {
		reset(repositorio);
	}

	private ResultActions criar() throws Exception {
		return mvc.perform(post("/api/solicitacoes").contentType(MediaType.APPLICATION_JSON).content(VALIDA));
	}

	private int total() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM solicitacao", Integer.class);
	}

	@Test
	void conflitoNaPrimeiraTentativaRecalculaASequencia() throws Exception {
		criar().andExpect(jsonPath("$.protocol").value("HGV-2026-00001"));
		clearInvocations(repositorio);

		// Primeira leitura desatualizada ("ninguém gravou ainda"); depois, o valor
		// real. O repositório é uma interface: a resposta padrão do spy é a que
		// delega ao bean verdadeiro.
		Answer<?> consultaReal = mockingDetails(repositorio).getMockCreationSettings().getDefaultAnswer();
		doReturn(Optional.empty())
				.doAnswer(consultaReal)
				.when(repositorio).findMaiorProtocoloEntre(anyString(), anyString());

		criar()
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.protocol").value("HGV-2026-00002"));

		verify(repositorio, times(2)).findMaiorProtocoloEntre(anyString(), anyString());
		assertThat(total()).isEqualTo(2);
		// A tentativa que falhou não deixou histórico órfão.
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM historico_status", Integer.class)).isEqualTo(2);
	}

	@Test
	void conflitoPersistenteEsgotaAsTentativasSemGravarNada() throws Exception {
		criar().andExpect(jsonPath("$.protocol").value("HGV-2026-00001"));
		clearInvocations(repositorio);

		doReturn(Optional.empty()).when(repositorio).findMaiorProtocoloEntre(anyString(), anyString());

		criar()
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("protocol-conflict"));

		verify(repositorio, times(SolicitacaoService.TENTATIVAS_PROTOCOLO))
				.findMaiorProtocoloEntre(anyString(), anyString());
		assertThat(total()).isEqualTo(1);
	}
}
