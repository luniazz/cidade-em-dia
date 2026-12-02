package br.com.cidadeemdia.api.erro;

import org.springframework.http.HttpStatus;

/**
 * Erro de negócio com status HTTP, código estável e mensagem em pt-BR segura
 * para exibir ao usuário. Os códigos seguem os do frontend
 * (RequestServiceErrorCode) quando existe equivalente.
 */
public abstract class ApiException extends RuntimeException {

	private final HttpStatus status;
	private final String codigo;

	protected ApiException(HttpStatus status, String codigo, String mensagem) {
		super(mensagem);
		this.status = status;
		this.codigo = codigo;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getCodigo() {
		return codigo;
	}
}
