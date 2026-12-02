package br.com.cidadeemdia.api.solicitacao;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

import br.com.cidadeemdia.api.config.TempoConfig;
import br.com.cidadeemdia.api.solicitacao.dto.EventoHistoricoResponse;
import br.com.cidadeemdia.api.solicitacao.dto.SolicitacaoAdminResponse;
import br.com.cidadeemdia.api.solicitacao.dto.SolicitacaoPublicaResponse;

/**
 * Converte entidades no contrato JSON do frontend (UrbanRequest).
 *
 * - "occurredAt" usa sempre o formato de Date.prototype.toISOString(), com
 *   exatamente três casas de milissegundos e sufixo Z, porque o validador do
 *   frontend aceita no máximo três casas decimais;
 * - "date" é a data civil da abertura no fuso America/Sao_Paulo;
 * - a timeline sai em ordem cronológica, com desempate pela ordem de inserção.
 */
public final class SolicitacaoMapper {

	private static final DateTimeFormatter INSTANTE_ISO = DateTimeFormatter
			.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'")
			.withZone(ZoneOffset.UTC);

	private static final Comparator<HistoricoStatus> ORDEM_CRONOLOGICA = Comparator
			.comparing(HistoricoStatus::getDataHora)
			.thenComparing(HistoricoStatus::getId, Comparator.nullsLast(Comparator.naturalOrder()));

	private SolicitacaoMapper() {
	}

	public static SolicitacaoPublicaResponse publica(Solicitacao s) {
		return new SolicitacaoPublicaResponse(
				s.getProtocolo(),
				s.getProtocolo(),
				s.getCategoria().getCodigo(),
				s.getEndereco(),
				s.getPontoReferencia(),
				s.getDescricao(),
				dataCivil(s.getDataAbertura()),
				s.getStatusAtual().getCodigo(),
				timeline(s));
	}

	public static SolicitacaoAdminResponse admin(Solicitacao s) {
		return new SolicitacaoAdminResponse(
				s.getProtocolo(),
				s.getProtocolo(),
				s.getCategoria().getCodigo(),
				s.getEndereco(),
				s.getPontoReferencia(),
				s.getDescricao(),
				s.getNomeSolicitante(),
				s.getEmailSolicitante(),
				dataCivil(s.getDataAbertura()),
				s.getStatusAtual().getCodigo(),
				timeline(s));
	}

	public static String instanteIso(Instant instante) {
		return INSTANTE_ISO.format(instante);
	}

	public static String dataCivil(Instant instante) {
		return LocalDate.ofInstant(instante, TempoConfig.FUSO_PADRAO).toString();
	}

	private static List<EventoHistoricoResponse> timeline(Solicitacao s) {
		return s.getHistorico().stream()
				.sorted(ORDEM_CRONOLOGICA)
				.map(evento -> new EventoHistoricoResponse(
						evento.getStatus().getCodigo(),
						instanteIso(evento.getDataHora()),
						evento.getObservacao()))
				.toList();
	}
}
