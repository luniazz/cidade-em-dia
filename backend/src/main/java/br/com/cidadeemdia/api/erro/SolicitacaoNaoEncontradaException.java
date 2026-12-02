package br.com.cidadeemdia.api.erro;

import org.springframework.http.HttpStatus;

public class SolicitacaoNaoEncontradaException extends ApiException {

	public SolicitacaoNaoEncontradaException(String protocolo) {
		super(HttpStatus.NOT_FOUND, "not-found",
				"Solicitação com protocolo \"" + protocolo + "\" não foi encontrada.");
	}
}
