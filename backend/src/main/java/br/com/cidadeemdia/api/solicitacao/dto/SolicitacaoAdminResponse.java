package br.com.cidadeemdia.api.solicitacao.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Visão administrativa de uma solicitação, usada somente sob /api/admin/**.
 *
 * Compatível com UrbanRequest do frontend, incluindo os dados de contato do
 * solicitante quando informados. Campos opcionais ausentes são omitidos do
 * JSON, nunca enviados como null.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SolicitacaoAdminResponse(
		String id,
		String protocol,
		String categoryId,
		String address,
		String reference,
		String description,
		String name,
		String email,
		String date,
		String status,
		List<EventoHistoricoResponse> timeline) {
}
