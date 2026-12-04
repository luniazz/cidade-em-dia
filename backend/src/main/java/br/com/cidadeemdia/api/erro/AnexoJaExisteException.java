package br.com.cidadeemdia.api.erro;

import org.springframework.http.HttpStatus;

/** Regra de no máximo uma foto por solicitação: a foto existente não é substituída. */
public class AnexoJaExisteException extends ApiException {

	public AnexoJaExisteException() {
		super(HttpStatus.CONFLICT, "attachment-already-exists", "Esta solicitação já possui uma foto.");
	}
}
