package br.com.cidadeemdia.api.solicitacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import br.com.cidadeemdia.api.erro.ProtocoloEsgotadoException;

class ProtocoloTest {

	@Test
	void formataNoPadraoHgvAnoSequenciaComZerosAEsquerda() {
		assertThat(Protocolo.formatar(2026, 1)).isEqualTo("HGV-2026-00001");
		assertThat(Protocolo.formatar(2026, 125)).isEqualTo("HGV-2026-00125");
		assertThat(Protocolo.formatar(2026, 99999)).isEqualTo("HGV-2026-99999");
	}

	@Test
	void rejeitaAnoOuSequenciaForaDoIntervalo() {
		assertThatThrownBy(() -> Protocolo.formatar(999, 1)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> Protocolo.formatar(10000, 1)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> Protocolo.formatar(2026, 0)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> Protocolo.formatar(2026, 100000)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void interpretaSomenteFormatoValido() {
		assertThat(Protocolo.interpretar("HGV-2026-00125")).contains(new Protocolo.Partes(2026, 125));
		assertThat(Protocolo.interpretar("hgv-2026-00125")).isEmpty();
		assertThat(Protocolo.interpretar("HGV-2026-0125")).isEmpty();
		assertThat(Protocolo.interpretar("HGV-2026-00000")).isEmpty();
		assertThat(Protocolo.interpretar("XYZ-2026-00001")).isEmpty();
		assertThat(Protocolo.interpretar(null)).isEmpty();
	}

	@Test
	void normalizaEntradaDoUsuario() {
		assertThat(Protocolo.normalizar("  hgv-2026-00001 ")).isEqualTo("HGV-2026-00001");
		assertThat(Protocolo.normalizar(null)).isEmpty();
	}

	@Test
	void proximaSequenciaContinuaAPartirDoMaiorDoAno() {
		assertThat(Protocolo.proximaSequencia(Optional.empty(), 2026)).isEqualTo(1);
		assertThat(Protocolo.proximaSequencia(Optional.of("HGV-2026-00125"), 2026)).isEqualTo(126);
		// Um maior protocolo de outro ano não influencia a sequência.
		assertThat(Protocolo.proximaSequencia(Optional.of("HGV-2025-00300"), 2026)).isEqualTo(1);
	}

	@Test
	void sequenciaEsgotadaGeraErroTipado() {
		assertThatThrownBy(() -> Protocolo.proximaSequencia(Optional.of("HGV-2026-99999"), 2026))
				.isInstanceOf(ProtocoloEsgotadoException.class)
				.hasMessageContaining("2026");
	}

	@Test
	void intervaloDoAnoParaConsulta() {
		assertThat(Protocolo.inicioDoAno(2026)).isEqualTo("HGV-2026-00000");
		assertThat(Protocolo.fimDoAno(2026)).isEqualTo("HGV-2026-99999");
	}
}
