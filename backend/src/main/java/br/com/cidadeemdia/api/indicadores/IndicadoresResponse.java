package br.com.cidadeemdia.api.indicadores;

import java.util.List;

/**
 * Indicadores públicos agregados. Mesmo formato de RequestAnalytics no
 * frontend (src/domain/requestAnalytics.ts). Contém somente contagens: nenhum
 * protocolo, endereço, nome ou e-mail.
 */
public record IndicadoresResponse(Kpis kpis, List<Categoria> categoryData, List<Dia> weeklySeries) {

	public record Kpis(
			long aguardandoAtendimento,
			long emAtendimento,
			long resolvidasNoMes,
			long totalSolicitacoes) {
	}

	/** Total por categoria; {@code name} é o nome oficial da categoria. */
	public record Categoria(String name, long value) {
	}

	/** Um dia da série dos últimos sete dias; {@code day} é a abreviação do dia da semana. */
	public record Dia(String day, long registradas, long resolvidas) {
	}
}
