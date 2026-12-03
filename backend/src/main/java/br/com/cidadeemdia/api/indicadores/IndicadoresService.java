package br.com.cidadeemdia.api.indicadores;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.cidadeemdia.api.config.TempoConfig;
import br.com.cidadeemdia.api.dominio.CategoriaRepository;
import br.com.cidadeemdia.api.solicitacao.HistoricoStatus;
import br.com.cidadeemdia.api.solicitacao.Solicitacao;
import br.com.cidadeemdia.api.solicitacao.SolicitacaoRepository;

/**
 * Calcula os indicadores com as mesmas regras de src/domain/requestAnalytics.ts:
 *
 * - aguardando atendimento: status atual "recebida";
 * - em atendimento: status atual "analise", "programada" ou "execucao";
 * - resolvidas no mês: solicitações com algum evento "resolvida" no mês civil atual;
 * - total: todas as solicitações;
 * - categorias: as cinco oficiais, na ordem do catálogo, inclusive com zero;
 * - últimos sete dias (incluindo hoje): registradas pela data de abertura e
 *   resolvidas pelos dias com evento "resolvida" (uma vez por dia e solicitação).
 *
 * "Mês" e "dia" são civis em America/Sao_Paulo (no frontend local, o fuso é o
 * do navegador).
 */
@Service
public class IndicadoresService {

	private static final Set<String> EM_ATENDIMENTO = Set.of("analise", "programada", "execucao");
	private static final String RESOLVIDA = "resolvida";

	private final SolicitacaoRepository solicitacoes;
	private final CategoriaRepository categorias;
	private final Clock clock;

	public IndicadoresService(SolicitacaoRepository solicitacoes, CategoriaRepository categorias, Clock clock) {
		this.solicitacoes = solicitacoes;
		this.categorias = categorias;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public IndicadoresResponse calcular() {
		LocalDate hoje = LocalDate.ofInstant(Instant.now(clock), TempoConfig.FUSO_PADRAO);
		YearMonth mesAtual = YearMonth.from(hoje);
		List<Solicitacao> todas = solicitacoes.findAllComHistorico();

		long aguardando = 0;
		long emAtendimento = 0;
		long resolvidasNoMes = 0;
		Map<String, Long> porCategoria = new LinkedHashMap<>();
		categorias.findAll(Sort.by("id")).forEach(c -> porCategoria.put(c.getCodigo(), 0L));

		Map<LocalDate, long[]> serie = new LinkedHashMap<>();
		for (int deslocamento = 6; deslocamento >= 0; deslocamento--) {
			serie.put(hoje.minusDays(deslocamento), new long[2]); // [registradas, resolvidas]
		}

		for (Solicitacao s : todas) {
			String status = s.getStatusAtual().getCodigo();
			if (status.equals("recebida")) {
				aguardando++;
			} else if (EM_ATENDIMENTO.contains(status)) {
				emAtendimento++;
			}

			porCategoria.merge(s.getCategoria().getCodigo(), 1L, Long::sum);

			long[] diaAbertura = serie.get(dataCivil(s.getDataAbertura()));
			if (diaAbertura != null) {
				diaAbertura[0]++;
			}

			Set<LocalDate> diasResolvida = s.getHistorico().stream()
					.filter(evento -> evento.getStatus().getCodigo().equals(RESOLVIDA))
					.map(HistoricoStatus::getDataHora)
					.map(IndicadoresService::dataCivil)
					.collect(Collectors.toSet());
			if (diasResolvida.stream().anyMatch(dia -> YearMonth.from(dia).equals(mesAtual))) {
				resolvidasNoMes++;
			}
			for (LocalDate dia : diasResolvida) {
				long[] valores = serie.get(dia);
				if (valores != null) {
					valores[1]++;
				}
			}
		}

		Map<String, String> nomes = new LinkedHashMap<>();
		categorias.findAll().forEach(c -> nomes.put(c.getCodigo(), c.getNome()));
		List<IndicadoresResponse.Categoria> categoryData = porCategoria.entrySet().stream()
				.map(e -> new IndicadoresResponse.Categoria(nomes.get(e.getKey()), e.getValue()))
				.toList();

		List<IndicadoresResponse.Dia> weeklySeries = new ArrayList<>();
		serie.forEach((dia, valores) -> weeklySeries.add(
				new IndicadoresResponse.Dia(abreviacao(dia.getDayOfWeek()), valores[0], valores[1])));

		return new IndicadoresResponse(
				new IndicadoresResponse.Kpis(aguardando, emAtendimento, resolvidasNoMes, todas.size()),
				categoryData,
				weeklySeries);
	}

	private static LocalDate dataCivil(Instant instante) {
		return LocalDate.ofInstant(instante, TempoConfig.FUSO_PADRAO);
	}

	/** Mesmos rótulos de WEEKDAY_LABELS_PT_BR no frontend. */
	static String abreviacao(DayOfWeek dia) {
		return switch (dia) {
			case SUNDAY -> "Dom";
			case MONDAY -> "Seg";
			case TUESDAY -> "Ter";
			case WEDNESDAY -> "Qua";
			case THURSDAY -> "Qui";
			case FRIDAY -> "Sex";
			case SATURDAY -> "Sáb";
		};
	}
}
