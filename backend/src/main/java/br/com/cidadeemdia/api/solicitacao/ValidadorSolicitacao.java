package br.com.cidadeemdia.api.solicitacao;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import br.com.cidadeemdia.api.solicitacao.dto.CriarSolicitacaoRequest;

/**
 * Validação do cadastro, equivalente a src/domain/requestForm.ts do frontend:
 * mesmos mínimos (após remover espaços externos), mesma expressão de e-mail e
 * mesmas mensagens. Os erros usam os nomes de campo do contrato da API.
 *
 * Os limites máximos não existem no formulário atual; vêm do tamanho das
 * colunas do modelo físico da Fase 3 e evitam erro de banco.
 *
 * O aceite de privacidade continua sendo apenas uma regra da interface e não
 * faz parte do contrato.
 */
public final class ValidadorSolicitacao {

	public static final int ENDERECO_MINIMO = 5;
	public static final int DESCRICAO_MINIMA = 10;
	public static final int ENDERECO_MAXIMO = 200;
	public static final int REFERENCIA_MAXIMA = 200;
	public static final int NOME_MAXIMO = 100;
	public static final int EMAIL_MAXIMO = 150;

	private static final Pattern FORMATO_EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

	private ValidadorSolicitacao() {
	}

	/**
	 * @param categoriaExiste informa se um código de categoria pertence ao catálogo oficial
	 * @return erros por campo; vazio quando os dados são válidos
	 */
	public static Map<String, String> validar(CriarSolicitacaoRequest dados, Predicate<String> categoriaExiste) {
		Map<String, String> erros = new LinkedHashMap<>();

		String categoria = aparar(dados.categoryId());
		if (categoria.isEmpty() || !categoriaExiste.test(categoria)) {
			erros.put("categoryId", "Selecione uma categoria.");
		}

		String endereco = aparar(dados.address());
		if (endereco.isEmpty()) {
			erros.put("address", "Informe o endereço.");
		} else if (endereco.length() < ENDERECO_MINIMO) {
			erros.put("address", "Informe um endereço com pelo menos " + ENDERECO_MINIMO + " caracteres.");
		} else if (endereco.length() > ENDERECO_MAXIMO) {
			erros.put("address", "Informe um endereço com no máximo " + ENDERECO_MAXIMO + " caracteres.");
		}

		String descricao = aparar(dados.description());
		if (descricao.isEmpty()) {
			erros.put("description", "Descreva o problema.");
		} else if (descricao.length() < DESCRICAO_MINIMA) {
			erros.put("description", "Descreva o problema com pelo menos " + DESCRICAO_MINIMA + " caracteres.");
		}

		if (aparar(dados.reference()).length() > REFERENCIA_MAXIMA) {
			erros.put("reference", "Informe um ponto de referência com no máximo " + REFERENCIA_MAXIMA + " caracteres.");
		}

		if (aparar(dados.name()).length() > NOME_MAXIMO) {
			erros.put("name", "Informe um nome com no máximo " + NOME_MAXIMO + " caracteres.");
		}

		String email = aparar(dados.email());
		if (!email.isEmpty() && !FORMATO_EMAIL.matcher(email).matches()) {
			erros.put("email", "E-mail inválido.");
		} else if (email.length() > EMAIL_MAXIMO) {
			erros.put("email", "Informe um e-mail com no máximo " + EMAIL_MAXIMO + " caracteres.");
		}

		return erros;
	}

	/** Remove espaços externos; null vira texto vazio. */
	static String aparar(String valor) {
		return valor == null ? "" : valor.strip();
	}

	/** Campo opcional: texto aparado, ou null quando vazio (omitido no JSON). */
	static String opcional(String valor) {
		String aparado = aparar(valor);
		return aparado.isEmpty() ? null : aparado;
	}
}
