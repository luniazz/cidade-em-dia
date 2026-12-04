package br.com.cidadeemdia.api.erro;

import org.springframework.http.HttpStatus;

/** A solicitação existe, mas não tem foto. */
public class AnexoNaoEncontradoException extends ApiException {

	public AnexoNaoEncontradoException() {
		super(HttpStatus.NOT_FOUND, "attachment-not-found", "Esta solicitação não possui foto.");
	}
}
