package br.com.cidadeemdia.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import br.com.cidadeemdia.api.seed.SeedSolicitacoesRunner;

/** Schema criado pelo Flyway: dados de domínio e restrições do modelo físico da Fase 3. */
@SpringBootTest
@ActiveProfiles("test")
@Import(TesteConfig.class)
class SchemaTest {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private ApplicationContext contexto;

	@BeforeEach
	void limpar() {
		jdbc.update("DELETE FROM anexo");
		jdbc.update("DELETE FROM historico_status");
		jdbc.update("DELETE FROM solicitacao");
	}

	@Test
	void codigosDeDominioCorrespondemAoFrontend() {
		assertThat(jdbc.queryForList("SELECT codigo FROM categoria ORDER BY id_categoria", String.class))
				.containsExactly("buracos-vias", "iluminacao-publica", "descarte-irregular", "poda-arvores", "sinalizacao");
		assertThat(jdbc.queryForList("SELECT codigo FROM status_solicitacao ORDER BY id_status", String.class))
				.containsExactly("recebida", "analise", "programada", "execucao", "resolvida");
		assertThat(jdbc.queryForList("SELECT codigo FROM perfil_usuario ORDER BY id_perfil", String.class))
				.containsExactly("cidadao", "atendente");
		assertThat(jdbc.queryForList("SELECT nome_status FROM status_solicitacao ORDER BY id_status", String.class))
				.containsExactly("Recebida", "Em análise", "Programada", "Em execução", "Resolvida");
	}

	@Test
	void seedNaoEhAplicadaForaDoPerfilDev() {
		assertThat(contexto.getBeansOfType(SeedSolicitacoesRunner.class)).isEmpty();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM solicitacao", Integer.class)).isZero();
	}

	@Test
	void protocoloForaDoFormatoEhRejeitadoPeloBanco() {
		assertThatThrownBy(() -> inserirSolicitacao("ABC-2026-1"))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> inserirSolicitacao("HGV-26-00001"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void protocoloDuplicadoEhRejeitadoPeloBanco() {
		inserirSolicitacao("HGV-2026-00001");
		assertThatThrownBy(() -> inserirSolicitacao("HGV-2026-00001"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void anexoRespeitaTiposTamanhoEUnicidade() {
		long id = inserirSolicitacao("HGV-2026-00001");

		assertThatThrownBy(() -> inserirAnexo(id, "image/gif", 100))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> inserirAnexo(id, "image/png", 0))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> inserirAnexo(id, "image/png", 5 * 1024 * 1024 + 1))
				.isInstanceOf(DataIntegrityViolationException.class);

		inserirAnexo(id, "image/webp", 5 * 1024 * 1024); // exatamente 5 MiB é aceito
		assertThatThrownBy(() -> inserirAnexo(id, "image/jpeg", 10))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	private long inserirSolicitacao(String protocolo) {
		jdbc.update("""
				INSERT INTO solicitacao (protocolo, id_categoria, id_status_atual, endereco, descricao, data_abertura)
				SELECT ?, c.id_categoria, s.id_status, 'Rua Teste, 1', 'Descrição de teste', CURRENT_TIMESTAMP
				FROM categoria c, status_solicitacao s
				WHERE c.codigo = 'sinalizacao' AND s.codigo = 'recebida'
				""", protocolo);
		return jdbc.queryForObject("SELECT id_solicitacao FROM solicitacao WHERE protocolo = ?", Long.class, protocolo);
	}

	private void inserirAnexo(long idSolicitacao, String tipo, long tamanho) {
		jdbc.update("""
				INSERT INTO anexo (id_solicitacao, nome_arquivo, tipo_arquivo, tamanho_arquivo, referencia_arquivo)
				VALUES (?, 'foto', ?, ?, 'ref')
				""", idSolicitacao, tipo, tamanho);
	}
}
