package br.com.cidadeemdia.api.erro;

import org.springframework.http.HttpStatus;

public class ProtocoloEsgotadoException extends ApiException {

	public ProtocoloEsgotadoException(int ano) {
		super(HttpStatus.CONFLICT, "protocol-exhausted",
				"Não foi possível gerar um novo protocolo para o ano " + ano
						+ ": limite de solicitações para o ano foi atingido.");
	}
}
