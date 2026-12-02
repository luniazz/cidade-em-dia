package br.com.cidadeemdia.api.solicitacao.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Evento da timeline. Mesmo formato de RequestTimelineEvent no frontend.
 *
 * @param occurredAt instante ISO 8601 em UTC com exatamente três casas de
 *                   milissegundos (ex.: "2026-08-28T12:14:00.000Z")
 * @param note       omitido no JSON quando não há observação
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EventoHistoricoResponse(String status, String occurredAt, String note) {
}
