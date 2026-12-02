package br.com.cidadeemdia.api.solicitacao;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

import br.com.cidadeemdia.api.solicitacao.dto.CriarSolicitacaoRequest;

/** Paridade com src/domain/requestForm.ts (mínimos após trim, e-mail opcional, mensagens). */
class ValidadorSolicitacaoTest {

	private static final Predicate<String> CATALOGO = Set.of(
			"buracos-vias", "iluminacao-publica", "descarte-irregular", "poda-arvores", "sinalizacao")::contains;

	private static CriarSolicitacaoRequest dados(String categoria, String endereco, String descricao, String email) {
		return new CriarSolicitacaoRequest(categoria, endereco, descricao, null, null, email);
	}

	@Test
	void dadosValidosSemNomeNemEmailNaoGeramErros() {
		assertThat(ValidadorSolicitacao.validar(
				dados("buracos-vias", "Rua A, 1", "Buraco grande na via", null), CATALOGO)).isEmpty();
	}

	@Test
	void camposObrigatoriosAusentes() {
		Map<String, String> erros = ValidadorSolicitacao.validar(dados(null, null, null, null), CATALOGO);
		assertThat(erros).containsExactly(
				Map.entry("categoryId", "Selecione uma categoria."),
				Map.entry("address", "Informe o endereço."),
				Map.entry("description", "Descreva o problema."));
	}

	@Test
	void minimosSaoAvaliadosAposRemoverEspacosExternos() {
		Map<String, String> erros = ValidadorSolicitacao.validar(
				dados("sinalizacao", "  Rua  ", "   curta    ", null), CATALOGO);
		assertThat(erros).containsEntry("address", "Informe um endereço com pelo menos 5 caracteres.");
		assertThat(erros).containsEntry("description", "Descreva o problema com pelo menos 10 caracteres.");
	}

	@Test
	void limitesMinimosExatosSaoAceitos() {
		assertThat(ValidadorSolicitacao.validar(
				dados("sinalizacao", " 12345 ", " 1234567890 ", null), CATALOGO)).isEmpty();
	}

	@Test
	void categoriaForaDoCatalogoEhRejeitada() {
		assertThat(ValidadorSolicitacao.validar(
				dados("calcada-danificada", "Rua A, 1", "Descrição válida aqui", null), CATALOGO))
				.containsEntry("categoryId", "Selecione uma categoria.");
	}

	@Test
	void emailSoEhValidadoQuandoPreenchido() {
		assertThat(ValidadorSolicitacao.validar(
				dados("sinalizacao", "Rua A, 1", "Descrição válida aqui", "   "), CATALOGO)).isEmpty();
		assertThat(ValidadorSolicitacao.validar(
				dados("sinalizacao", "Rua A, 1", "Descrição válida aqui", " maria@example.com "), CATALOGO)).isEmpty();
		assertThat(ValidadorSolicitacao.validar(
				dados("sinalizacao", "Rua A, 1", "Descrição válida aqui", "maria@exemplo"), CATALOGO))
				.containsEntry("email", "E-mail inválido.");
		assertThat(ValidadorSolicitacao.validar(
				dados("sinalizacao", "Rua A, 1", "Descrição válida aqui", "ma ria@example.com"), CATALOGO))
				.containsEntry("email", "E-mail inválido.");
	}

	@Test
	void limitesMaximosDoModeloFisico() {
		CriarSolicitacaoRequest longo = new CriarSolicitacaoRequest(
				"sinalizacao",
				"R".repeat(201),
				"Descrição válida aqui",
				"P".repeat(201),
				"N".repeat(101),
				"a".repeat(140) + "@example.com");
		Map<String, String> erros = ValidadorSolicitacao.validar(longo, CATALOGO);
		assertThat(erros).containsOnlyKeys("address", "reference", "name", "email");

		CriarSolicitacaoRequest noLimite = new CriarSolicitacaoRequest(
				"sinalizacao",
				"R".repeat(200),
				"Descrição válida aqui",
				"P".repeat(200),
				"N".repeat(100),
				"a".repeat(138) + "@example.com");
		assertThat(ValidadorSolicitacao.validar(noLimite, CATALOGO)).isEmpty();
	}

	@Test
	void opcionalVazioViraNull() {
		assertThat(ValidadorSolicitacao.opcional(null)).isNull();
		assertThat(ValidadorSolicitacao.opcional("   ")).isNull();
		assertThat(ValidadorSolicitacao.opcional("  Nota ")).isEqualTo("Nota");
	}
}
