package br.com.cidadeemdia.api.solicitacao;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import br.com.cidadeemdia.api.erro.ProtocoloEsgotadoException;

/**
 * Regras puras do protocolo público HGV-AAAA-NNNNN, equivalentes a
 * src/utils/protocol.ts do frontend. Não acessa banco nem relógio.
 */
public final class Protocolo {

	public static final int ANO_MINIMO = 1000;
	public static final int ANO_MAXIMO = 9999;
	public static final int SEQUENCIA_MINIMA = 1;
	public static final int SEQUENCIA_MAXIMA = 99999;

	private static final Pattern FORMATO = Pattern.compile("^HGV-(\\d{4})-(\\d{5})$");

	/** Partes de um protocolo válido. */
	public record Partes(int ano, int sequencia) {
	}

	private Protocolo() {
	}

	public static String formatar(int ano, int sequencia) {
		if (ano < ANO_MINIMO || ano > ANO_MAXIMO) {
			throw new IllegalArgumentException("O ano do protocolo deve possuir quatro dígitos.");
		}
		if (sequencia < SEQUENCIA_MINIMA || sequencia > SEQUENCIA_MAXIMA) {
			throw new IllegalArgumentException("A sequência do protocolo deve estar entre 1 e 99999.");
		}
		return String.format(Locale.ROOT, "HGV-%04d-%05d", ano, sequencia);
	}

	public static Optional<Partes> interpretar(String valor) {
		if (valor == null) {
			return Optional.empty();
		}
		Matcher matcher = FORMATO.matcher(valor);
		if (!matcher.matches()) {
			return Optional.empty();
		}
		int ano = Integer.parseInt(matcher.group(1));
		int sequencia = Integer.parseInt(matcher.group(2));
		if (ano < ANO_MINIMO || sequencia < SEQUENCIA_MINIMA) {
			return Optional.empty();
		}
		return Optional.of(new Partes(ano, sequencia));
	}

	/** Normaliza a entrada do usuário para busca: remove espaços externos e usa maiúsculas. */
	public static String normalizar(String valor) {
		return valor == null ? "" : valor.trim().toUpperCase(Locale.ROOT);
	}

	/** Limite inferior dos protocolos de um ano (a sequência 00000 nunca é gerada). */
	public static String inicioDoAno(int ano) {
		return String.format(Locale.ROOT, "HGV-%04d-00000", ano);
	}

	/** Limite superior dos protocolos de um ano. */
	public static String fimDoAno(int ano) {
		return String.format(Locale.ROOT, "HGV-%04d-99999", ano);
	}

	/**
	 * Próxima sequência do ano a partir do maior protocolo existente nesse ano.
	 *
	 * @throws ProtocoloEsgotadoException quando a sequência 99999 já foi usada
	 */
	public static int proximaSequencia(Optional<String> maiorProtocoloDoAno, int ano) {
		int maior = maiorProtocoloDoAno
				.flatMap(Protocolo::interpretar)
				.filter(partes -> partes.ano() == ano)
				.map(Partes::sequencia)
				.orElse(0);
		if (maior >= SEQUENCIA_MAXIMA) {
			throw new ProtocoloEsgotadoException(ano);
		}
		return maior + 1;
	}
}
