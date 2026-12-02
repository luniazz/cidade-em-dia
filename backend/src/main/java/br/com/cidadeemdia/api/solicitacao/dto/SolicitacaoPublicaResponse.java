package br.com.cidadeemdia.api.solicitacao.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Visão pública de uma solicitação, usada por endpoints sem autenticação.
 *
 * Compatível com UrbanRequest do frontend, mas sem os dados pessoais do
 * solicitante (name e email, que são opcionais no tipo do frontend). Campos
 * opcionais ausentes são omitidos do JSON, nunca enviados como null.
 *
 * {@code id} é o próprio protocolo: o ID numérico interno do banco não é exposto.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SolicitacaoPublicaResponse(
		String id,
		String protocol,
		String categoryId,
		String address,
		String reference,
		String description,
		String date,
		String status,
		List<EventoHistoricoResponse> timeline) {
}
