package br.com.cidadeemdia.api.erro;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;

/** Dados de entrada inválidos, com a mensagem de cada campo. */
public class ValidacaoException extends ApiException {

	private final Map<String, String> campos;

	public ValidacaoException(Map<String, String> campos) {
		super(HttpStatus.BAD_REQUEST, "validation-failed", "Verifique os dados informados.");
		// Preserva a ordem dos campos (a mesma do formulário) na resposta.
		this.campos = Collections.unmodifiableMap(new LinkedHashMap<>(campos));
	}

	public Map<String, String> getCampos() {
		return campos;
	}
}
