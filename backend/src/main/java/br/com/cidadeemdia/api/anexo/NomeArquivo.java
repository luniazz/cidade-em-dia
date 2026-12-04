package br.com.cidadeemdia.api.anexo;

import java.nio.charset.StandardCharsets;

/**
 * Normaliza o nome original do arquivo para ser guardado apenas como
 * metadado (coluna NOME_ARQUIVO). Esse nome nunca é usado para montar o
 * caminho físico do arquivo no servidor.
 */
final class NomeArquivo {

	/** Limite da coluna NOME_ARQUIVO, contado em bytes UTF-8 (semântica padrão do Oracle). */
	static final int LIMITE_BYTES = 150;

	static final String PADRAO = "imagem";

	private NomeArquivo() {
	}

	static String normalizar(String original) {
		if (original == null) {
			return PADRAO;
		}
		// Descarta qualquer diretório informado pelo cliente ("../../x.png", "C:\\x.png").
		String nome = original.substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1);
		nome = nome.replaceAll("\\p{Cntrl}", "").strip();
		if (nome.isEmpty() || nome.equals(".") || nome.equals("..")) {
			return PADRAO;
		}
		return truncarEmBytes(nome, LIMITE_BYTES);
	}

	/** Corta o texto sem ultrapassar o limite de bytes e sem partir um caractere ao meio. */
	private static String truncarEmBytes(String texto, int limite) {
		if (texto.getBytes(StandardCharsets.UTF_8).length <= limite) {
			return texto;
		}
		StringBuilder resultado = new StringBuilder();
		int bytes = 0;
		for (int i = 0; i < texto.length();) {
			int codePoint = texto.codePointAt(i);
			int tamanho = new String(Character.toChars(codePoint)).getBytes(StandardCharsets.UTF_8).length;
			if (bytes + tamanho > limite) {
				break;
			}
			resultado.appendCodePoint(codePoint);
			bytes += tamanho;
			i += Character.charCount(codePoint);
		}
		return resultado.toString();
	}
}
