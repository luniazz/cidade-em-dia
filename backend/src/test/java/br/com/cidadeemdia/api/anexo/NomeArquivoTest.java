package br.com.cidadeemdia.api.anexo;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class NomeArquivoTest {

	@Test
	void removeDiretoriosECaracteresDeControle() {
		assertThat(NomeArquivo.normalizar("../../etc/passwd")).isEqualTo("passwd");
		assertThat(NomeArquivo.normalizar("C:\\Windows\\foto.png")).isEqualTo("foto.png");
		assertThat(NomeArquivo.normalizar("fo\u0000to\n.png")).isEqualTo("foto.png");
	}

	@Test
	void nomeAusenteOuVazioUsaPadrao() {
		assertThat(NomeArquivo.normalizar(null)).isEqualTo(NomeArquivo.PADRAO);
		assertThat(NomeArquivo.normalizar("   ")).isEqualTo(NomeArquivo.PADRAO);
		assertThat(NomeArquivo.normalizar("..")).isEqualTo(NomeArquivo.PADRAO);
		assertThat(NomeArquivo.normalizar("pasta/")).isEqualTo(NomeArquivo.PADRAO);
	}

	@Test
	void limitaA150BytesSemPartirCaracteres() {
		String nome = NomeArquivo.normalizar("ç".repeat(100) + ".png");
		assertThat(nome.getBytes(StandardCharsets.UTF_8)).hasSize(150);
		assertThat(nome).isEqualTo("ç".repeat(75));
	}
}
