package br.com.cidadeemdia.api.solicitacao.dto;

/**
 * Corpo de POST /api/admin/solicitacoes/{protocolo}/historico. Mesmo formato
 * de UpdateStatusInput no frontend. Qualquer status pode suceder qualquer outro.
 */
public record AtualizarStatusRequest(String status, String note) {
}
