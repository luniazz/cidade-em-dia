package br.com.cidadeemdia.api.erro;

import org.springframework.http.HttpStatus;

/** Cadastros simultâneos disputaram o mesmo protocolo e as novas tentativas se esgotaram. */
public class ProtocoloEmConflitoException extends ApiException {

	public ProtocoloEmConflitoException() {
		super(HttpStatus.CONFLICT, "protocol-conflict",
				"Não foi possível registrar a solicitação agora. Tente novamente.");
	}
}
