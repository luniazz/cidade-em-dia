package br.com.cidadeemdia.api.anexo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Guarda o conteúdo das fotos em um diretório do servidor, configurado por
 * {@code cidade-em-dia.anexos.diretorio}.
 *
 * O nome físico de cada arquivo é gerado aqui (UUID + extensão do formato
 * validado) e nunca vem do cliente: isso impede path traversal e a
 * sobrescrita de arquivos existentes. A referência é o único dado gravado no
 * banco e nunca é devolvida nas respostas da API.
 */
@Component
public class ArmazenamentoAnexos {

	private static final Logger log = LoggerFactory.getLogger(ArmazenamentoAnexos.class);

	private static final Pattern REFERENCIA_VALIDA = Pattern
			.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)");

	private final Path diretorio;

	public ArmazenamentoAnexos(@Value("${cidade-em-dia.anexos.diretorio}") String diretorio) {
		this.diretorio = Path.of(diretorio).toAbsolutePath().normalize();
	}

	/** Grava um novo arquivo e devolve a referência gerada. Nunca sobrescreve. */
	String gravar(byte[] conteudo, String extensao) {
		String referencia = UUID.randomUUID() + "." + extensao;
		Path destino = resolver(referencia);
		try {
			Files.createDirectories(diretorio);
			Files.write(destino, conteudo, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
		} catch (IOException e) {
			remover(referencia);
			throw new UncheckedIOException("Não foi possível gravar o anexo", e);
		}
		return referencia;
	}

	byte[] ler(String referencia) {
		try {
			return Files.readAllBytes(resolver(referencia));
		} catch (IOException e) {
			throw new UncheckedIOException("Não foi possível ler o anexo " + referencia, e);
		}
	}

	Instant modificadoEm(String referencia) {
		try {
			return Files.getLastModifiedTime(resolver(referencia)).toInstant();
		} catch (IOException e) {
			throw new UncheckedIOException("Não foi possível ler o anexo " + referencia, e);
		}
	}

	/** Remove o arquivo, se existir. Falhas são apenas registradas no log. */
	void remover(String referencia) {
		try {
			Files.deleteIfExists(resolver(referencia));
		} catch (IOException | RuntimeException e) {
			log.warn("Não foi possível remover o anexo {}", referencia, e);
		}
	}

	/**
	 * Converte a referência em caminho, aceitando apenas referências no formato
	 * gerado por {@link #gravar} e somente dentro do diretório configurado.
	 */
	private Path resolver(String referencia) {
		if (referencia == null || !REFERENCIA_VALIDA.matcher(referencia).matches()) {
			throw new IllegalArgumentException("Referência de anexo inválida");
		}
		Path caminho = diretorio.resolve(referencia).normalize();
		if (!diretorio.equals(caminho.getParent())) {
			throw new IllegalArgumentException("Referência de anexo fora do diretório configurado");
		}
		return caminho;
	}
}
