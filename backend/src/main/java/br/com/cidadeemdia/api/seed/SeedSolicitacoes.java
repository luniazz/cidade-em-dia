package br.com.cidadeemdia.api.seed;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Seed determinística das 100 solicitações de demonstração.
 *
 * Porta fiel de src/data/seedRequests.ts e src/data/demoRequests.ts do
 * frontend: 94 registros gerados (HGV-2026-00001 a 00094) mais os seis
 * demonstrativos (HGV-2026-00120 a 00125), na distribuição 32/27/18/13/10 e na
 * mesma ordem de inserção. Não usa data atual nem aleatoriedade.
 *
 * Diferenças intencionais: "photo" (URL legada) e "adminNote" não fazem parte
 * do modelo do backend nesta etapa e não são incluídos.
 */
public final class SeedSolicitacoes {

	public static final int ANO = 2026;

	public static final List<String> STATUS = List.of("recebida", "analise", "programada", "execucao", "resolvida");

	/** Evento da timeline da seed. {@code note} pode ser null. */
	public record EventoSeed(String status, Instant occurredAt, String note) {
	}

	/**
	 * Solicitação da seed. {@code date} é a data civil esperada; a data de
	 * abertura persistida é o instante do primeiro evento.
	 */
	public record SolicitacaoSeed(
			String protocol,
			String categoryId,
			String address,
			String reference,
			String description,
			String name,
			String email,
			String date,
			String status,
			List<EventoSeed> timeline) {
	}

	private record EspecificacaoCategoria(String id, int total, String prefixoEndereco, String descricao) {
	}

	private static final List<EspecificacaoCategoria> CATEGORIAS = List.of(
			new EspecificacaoCategoria("buracos-vias", 32, "Rua das Flores",
					"Buraco na via com risco para veículos e pedestres."),
			new EspecificacaoCategoria("iluminacao-publica", 27, "Av. Brasil",
					"Poste de iluminação pública apagado ou com defeito."),
			new EspecificacaoCategoria("descarte-irregular", 18, "Rua Ipiranga",
					"Descarte irregular de resíduos em via ou terreno público."),
			new EspecificacaoCategoria("poda-arvores", 13, "Rua dos Pinheiros",
					"Árvore com galhos precisando de poda."),
			new EspecificacaoCategoria("sinalizacao", 10, "Rua Marechal Deodoro",
					"Sinalização de trânsito danificada ou ausente."));

	private SeedSolicitacoes() {
	}

	public static List<SolicitacaoSeed> gerar() {
		List<SolicitacaoSeed> demos = demonstrativas();
		List<SolicitacaoSeed> resultado = new ArrayList<>();
		int sequencia = 1;

		for (EspecificacaoCategoria categoria : CATEGORIAS) {
			List<SolicitacaoSeed> demosDaCategoria = demos.stream()
					.filter(demo -> demo.categoryId().equals(categoria.id()))
					.toList();
			int quantidadeGerada = categoria.total() - demosDaCategoria.size();

			for (int i = 0; i < quantidadeGerada; i++) {
				resultado.add(gerada(sequencia, categoria));
				sequencia++;
			}
			resultado.addAll(demosDaCategoria);
		}

		return List.copyOf(resultado);
	}

	private static SolicitacaoSeed gerada(int sequencia, EspecificacaoCategoria categoria) {
		String status = STATUS.get(sequencia % STATUS.size());
		int mes = ((sequencia - 1) % 12) + 1;
		int dia = ((sequencia - 1) % 28) + 1;
		String data = String.format(Locale.ROOT, "%d-%02d-%02d", ANO, mes, dia);
		int bairro = (sequencia % 10) + 1;

		// Meio-dia UTC fixo, como no frontend: 09:00 em America/Sao_Paulo, no mesmo dia civil.
		Instant instante = Instant.parse(data + "T12:00:00.000Z");
		List<EventoSeed> timeline = STATUS.subList(0, STATUS.indexOf(status) + 1).stream()
				.map(s -> new EventoSeed(s, instante, null))
				.toList();

		return new SolicitacaoSeed(
				String.format(Locale.ROOT, "HGV-%d-%05d", ANO, sequencia),
				categoria.id(),
				categoria.prefixoEndereco() + ", " + (100 + sequencia) + " — Bairro " + bairro,
				null,
				categoria.descricao(),
				null,
				null,
				data,
				status,
				timeline);
	}

	private static EventoSeed evento(String status, String instante) {
		return new EventoSeed(status, Instant.parse(instante), null);
	}

	private static EventoSeed evento(String status, String instante, String observacao) {
		return new EventoSeed(status, Instant.parse(instante), observacao);
	}

	/** Os seis registros de demoRequests.ts, na mesma ordem. */
	private static List<SolicitacaoSeed> demonstrativas() {
		return List.of(
				new SolicitacaoSeed(
						"HGV-2026-00125", "buracos-vias",
						"Rua das Flores, 320 — Bairro Centro",
						"Em frente ao Supermercado Extra",
						"Buraco de aproximadamente 50cm de diâmetro no meio da pista, causando risco aos motoristas e ciclistas.",
						"Maria Aparecida Santos", "maria.santos@example.com",
						"2026-08-28", "execucao",
						List.of(
								evento("recebida", "2026-08-28T12:14:00.000Z"),
								evento("analise", "2026-08-29T17:30:00.000Z", "Equipe de vistoria acionada."),
								evento("programada", "2026-09-01T11:00:00.000Z", "Serviço agendado para 04/09."),
								evento("execucao", "2026-09-04T10:45:00.000Z"))),
				new SolicitacaoSeed(
						"HGV-2026-00124", "iluminacao-publica",
						"Av. Brasil, 1450 — Bairro Jardim Novo",
						"Próximo à Escola Municipal João XXIII",
						"Três postes consecutivos apagados há mais de uma semana, deixando a rua escura à noite.",
						"Carlos Eduardo Oliveira", "carlos.oliveira@example.com",
						"2026-08-27", "programada",
						List.of(
								evento("recebida", "2026-08-27T23:05:00.000Z"),
								evento("analise", "2026-08-28T13:00:00.000Z"),
								evento("programada", "2026-09-02T12:15:00.000Z", "Manutenção agendada."))),
				new SolicitacaoSeed(
						"HGV-2026-00123", "descarte-irregular",
						"Rua Ipiranga, 78 — Bairro Vila Operária",
						"Terreno baldio na esquina com Rua Pará",
						"Grande quantidade de entulho e lixo doméstico descartados irregularmente no terreno.",
						"Ana Paula Ferreira", "anapaula@example.com",
						"2026-08-25", "resolvida",
						List.of(
								evento("recebida", "2026-08-25T14:30:00.000Z"),
								evento("analise", "2026-08-26T12:00:00.000Z"),
								evento("programada", "2026-08-27T17:00:00.000Z"),
								evento("execucao", "2026-08-29T10:00:00.000Z"),
								evento("resolvida", "2026-08-29T18:40:00.000Z",
										"Área limpa. Placa de proibição instalada."))),
				new SolicitacaoSeed(
						"HGV-2026-00122", "sinalizacao",
						"Rua Marechal Deodoro, 560 — Bairro São Lucas",
						"Cruzamento com Rua Sete de Setembro",
						"Placa de PARE completamente amassada e ilegível após acidente.",
						"João Batista Lima", "joao.lima@example.com",
						"2026-08-24", "analise",
						List.of(
								evento("recebida", "2026-08-24T20:20:00.000Z"),
								evento("analise", "2026-08-25T12:10:00.000Z"))),
				new SolicitacaoSeed(
						"HGV-2026-00121", "poda-arvores",
						"Rua dos Pinheiros, 210 — Bairro Parque Verde",
						"Em frente à residência número 210",
						"Galhos de árvore grande obstruindo fiação elétrica e parte da calçada.",
						"Fernanda Costa Ribeiro", "fernanda.ribeiro@example.com",
						"2026-08-23", "recebida",
						List.of(evento("recebida", "2026-08-23T17:05:00.000Z"))),
				new SolicitacaoSeed(
						"HGV-2026-00120", "iluminacao-publica",
						"Av. Independência, 890 — Bairro Centro",
						"Em frente à agência do Banco do Brasil",
						"Poste de iluminação apagado, deixando o trecho escuro à noite.",
						"Roberto Alves Mendes", "roberto.mendes@example.com",
						"2026-08-22", "resolvida",
						List.of(
								evento("recebida", "2026-08-22T11:30:00.000Z"),
								evento("analise", "2026-08-23T13:00:00.000Z"),
								evento("programada", "2026-08-25T17:00:00.000Z"),
								evento("execucao", "2026-08-28T10:00:00.000Z"),
								evento("resolvida", "2026-08-28T19:00:00.000Z",
										"Poste substituído e iluminação reestabelecida."))));
	}
}
