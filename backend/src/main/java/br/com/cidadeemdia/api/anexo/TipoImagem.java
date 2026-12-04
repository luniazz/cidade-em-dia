package br.com.cidadeemdia.api.anexo;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * Formatos de imagem aceitos, com a assinatura binária ("magic bytes") de
 * cada um. O tipo informado pelo navegador é só uma declaração do cliente: o
 * conteúdo também precisa começar com a assinatura do formato declarado.
 */
enum TipoImagem {

	JPEG("image/jpeg", "jpg"),
	PNG("image/png", "png"),
	WEBP("image/webp", "webp");

	private static final byte[] ASSINATURA_JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };
	private static final byte[] ASSINATURA_PNG = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A };
	private static final byte[] RIFF = { 'R', 'I', 'F', 'F' };
	private static final byte[] WEBP_MARCA = { 'W', 'E', 'B', 'P' };

	private final String mime;
	private final String extensao;

	TipoImagem(String mime, String extensao) {
		this.mime = mime;
		this.extensao = extensao;
	}

	String mime() {
		return mime;
	}

	String extensao() {
		return extensao;
	}

	/** Interpreta o Content-Type da parte enviada, ignorando parâmetros e maiúsculas. */
	static Optional<TipoImagem> porMime(String contentType) {
		if (contentType == null) {
			return Optional.empty();
		}
		String semParametros = contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
		return Arrays.stream(values()).filter(t -> t.mime.equals(semParametros)).findFirst();
	}

	/** {@code true} se o conteúdo começa com a assinatura deste formato. */
	boolean conteudoCorresponde(byte[] conteudo) {
		return switch (this) {
			case JPEG -> comecaCom(conteudo, 0, ASSINATURA_JPEG);
			case PNG -> comecaCom(conteudo, 0, ASSINATURA_PNG);
			// RIFF <tamanho de 4 bytes> WEBP
			case WEBP -> comecaCom(conteudo, 0, RIFF) && comecaCom(conteudo, 8, WEBP_MARCA);
		};
	}

	private static boolean comecaCom(byte[] conteudo, int deslocamento, byte[] assinatura) {
		if (conteudo.length < deslocamento + assinatura.length) {
			return false;
		}
		for (int i = 0; i < assinatura.length; i++) {
			if (conteudo[deslocamento + i] != assinatura[i]) {
				return false;
			}
		}
		return true;
	}
}
