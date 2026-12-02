package br.com.cidadeemdia.api.erro;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Corpo padrão de erro da API.
 *
 * @param code    código estável para o frontend decidir o que fazer
 * @param message mensagem em pt-BR segura para exibir
 * @param fields  erros por campo; presente apenas em validation-failed
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(String code, String message, Map<String, String> fields) {

	public ApiError(String code, String message) {
		this(code, message, null);
	}
}
