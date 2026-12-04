package br.com.cidadeemdia.api.anexo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArmazenamentoAnexosTest {

	@TempDir
	Path diretorio;

	@Test
	void gravaComReferenciaGeradaENaoReutilizaNomes() throws Exception {
		ArmazenamentoAnexos armazenamento = new ArmazenamentoAnexos(diretorio.toString());
		String a = armazenamento.gravar(new byte[] { 1 }, "png");
		String b = armazenamento.gravar(new byte[] { 2 }, "png");

		assertThat(a).isNotEqualTo(b).matches("[0-9a-f-]{36}\\.png");
		assertThat(armazenamento.ler(a)).containsExactly(1);
		assertThat(armazenamento.ler(b)).containsExactly(2);
		assertThat(Files.list(diretorio)).hasSize(2);
	}

	@Test
	void recusaReferenciasForaDoFormatoGerado() {
		ArmazenamentoAnexos armazenamento = new ArmazenamentoAnexos(diretorio.toString());
		for (String referencia : new String[] { "../segredo.png", "foto.png", "/etc/passwd",
				"00000000-0000-0000-0000-000000000000.exe" }) {
			assertThatThrownBy(() -> armazenamento.ler(referencia)).isInstanceOf(IllegalArgumentException.class);
		}
	}

	@Test
	void removerReferenciaInexistenteNaoFalha() {
		ArmazenamentoAnexos armazenamento = new ArmazenamentoAnexos(diretorio.toString());
		armazenamento.remover("00000000-0000-0000-0000-000000000000.png");
		assertThat(diretorio).isEmptyDirectory();
	}
}
