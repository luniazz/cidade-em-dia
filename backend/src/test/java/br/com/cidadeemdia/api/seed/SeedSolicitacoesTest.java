package br.com.cidadeemdia.api.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import br.com.cidadeemdia.api.config.TempoConfig;
import br.com.cidadeemdia.api.seed.SeedSolicitacoes.EventoSeed;
import br.com.cidadeemdia.api.seed.SeedSolicitacoes.SolicitacaoSeed;

/** Paridade com src/data/seedRequests.test.ts. */
class SeedSolicitacoesTest {

	private final List<SolicitacaoSeed> seed = SeedSolicitacoes.gerar();

	@Test
	void geraExatamenteCemRegistrosComProtocolosUnicos() {
		assertThat(seed).hasSize(100);
		assertThat(seed.stream().map(SolicitacaoSeed::protocol).distinct()).hasSize(100);
	}

	@Test
	void respeitaADistribuicaoOficialPorCategoria() {
		Map<String, Long> porCategoria = seed.stream()
				.collect(Collectors.groupingBy(SolicitacaoSeed::categoryId, Collectors.counting()));
		assertThat(porCategoria).containsExactlyInAnyOrderEntriesOf(Map.of(
				"buracos-vias", 32L,
				"iluminacao-publica", 27L,
				"descarte-irregular", 18L,
				"poda-arvores", 13L,
				"sinalizacao", 10L));
	}

	@Test
	void preservaAOrdemDeInsercaoDoFrontend() {
		List<String> protocolos = seed.stream().map(SolicitacaoSeed::protocol).toList();
		assertThat(protocolos.getFirst()).isEqualTo("HGV-2026-00001");
		assertThat(protocolos.get(30)).isEqualTo("HGV-2026-00031");
		assertThat(protocolos.get(31)).isEqualTo("HGV-2026-00125");
		assertThat(protocolos.subList(57, 59)).containsExactly("HGV-2026-00124", "HGV-2026-00120");
		assertThat(protocolos.getLast()).isEqualTo("HGV-2026-00122");
	}

	@Test
	void incluiOsSeisRegistrosDemonstrativosComDadosDeContato() {
		Map<String, SolicitacaoSeed> porProtocolo = seed.stream()
				.collect(Collectors.toMap(SolicitacaoSeed::protocol, Function.identity()));
		for (int sequencia = 120; sequencia <= 125; sequencia++) {
			SolicitacaoSeed demo = porProtocolo.get("HGV-2026-00" + sequencia);
			assertThat(demo).isNotNull();
			assertThat(demo.name()).isNotBlank();
			assertThat(demo.email()).contains("@example.com");
			assertThat(demo.reference()).isNotBlank();
		}
		assertThat(porProtocolo.get("HGV-2026-00125").timeline()).extracting(EventoSeed::note)
				.containsExactly(null, "Equipe de vistoria acionada.", "Serviço agendado para 04/09.", null);
	}

	@Test
	void registrosGeradosSaoAnonimosESemReferencia() {
		seed.stream().filter(s -> s.name() == null).forEach(s -> {
			assertThat(s.email()).isNull();
			assertThat(s.reference()).isNull();
		});
		assertThat(seed.stream().filter(s -> s.name() == null)).hasSize(94);
	}

	@Test
	void timelinesSaoValidasParaOFrontend() {
		for (SolicitacaoSeed s : seed) {
			List<EventoSeed> timeline = s.timeline();
			assertThat(timeline).isNotEmpty();
			assertThat(timeline.getFirst().status()).isEqualTo("recebida");
			assertThat(timeline.getLast().status()).as(s.protocol()).isEqualTo(s.status());
			for (int i = 1; i < timeline.size(); i++) {
				assertThat(timeline.get(i).occurredAt()).isAfterOrEqualTo(timeline.get(i - 1).occurredAt());
			}
		}
	}

	@Test
	void dataCivilEmSaoPauloCoincideComADataOriginal() {
		for (SolicitacaoSeed s : seed) {
			LocalDate abertura = LocalDate.ofInstant(s.timeline().getFirst().occurredAt(), TempoConfig.FUSO_PADRAO);
			assertThat(abertura.toString()).as(s.protocol()).isEqualTo(s.date());
		}
	}

	@Test
	void statusGeradoSegueASequenciaModuloCinco() {
		SolicitacaoSeed primeira = seed.getFirst();
		assertThat(primeira.status()).isEqualTo("analise");
		assertThat(primeira.date()).isEqualTo("2026-01-01");
		assertThat(primeira.address()).isEqualTo("Rua das Flores, 101 — Bairro 2");
		assertThat(primeira.timeline()).extracting(EventoSeed::status).containsExactly("recebida", "analise");
	}
}
