package br.com.cidadeemdia.api.solicitacao.dto;

/**
 * Corpo de POST /api/solicitacoes. Mesmo formato de CreateUrbanRequestInput
 * no frontend. Protocolo, data, status e histórico são gerados pelo backend.
 */
public record CriarSolicitacaoRequest(
		String categoryId,
		String address,
		String description,
		String reference,
		String name,
		String email) {
}
