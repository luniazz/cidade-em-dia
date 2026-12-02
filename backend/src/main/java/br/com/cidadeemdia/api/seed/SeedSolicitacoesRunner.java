package br.com.cidadeemdia.api.seed;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.cidadeemdia.api.dominio.Categoria;
import br.com.cidadeemdia.api.dominio.CategoriaRepository;
import br.com.cidadeemdia.api.dominio.StatusSolicitacao;
import br.com.cidadeemdia.api.dominio.StatusSolicitacaoRepository;
import br.com.cidadeemdia.api.seed.SeedSolicitacoes.EventoSeed;
import br.com.cidadeemdia.api.seed.SeedSolicitacoes.SolicitacaoSeed;
import br.com.cidadeemdia.api.solicitacao.Solicitacao;
import br.com.cidadeemdia.api.solicitacao.SolicitacaoRepository;

/**
 * Aplica a seed somente no perfil "dev" e somente quando não existe nenhuma
 * solicitação. Com dados existentes, nada é alterado.
 *
 * Roda ao fim da criação dos beans, antes de o servidor HTTP aceitar
 * conexões, para que nenhuma requisição veja a base parcialmente populada.
 */
@Component
@Profile("dev")
public class SeedSolicitacoesRunner implements SmartInitializingSingleton {

	private static final Logger log = LoggerFactory.getLogger(SeedSolicitacoesRunner.class);

	private final SolicitacaoRepository solicitacoes;
	private final CategoriaRepository categorias;
	private final StatusSolicitacaoRepository status;
	private final TransactionTemplate transacao;

	public SeedSolicitacoesRunner(
			SolicitacaoRepository solicitacoes,
			CategoriaRepository categorias,
			StatusSolicitacaoRepository status,
			PlatformTransactionManager transactionManager) {
		this.solicitacoes = solicitacoes;
		this.categorias = categorias;
		this.status = status;
		this.transacao = new TransactionTemplate(transactionManager);
	}

	@Override
	public void afterSingletonsInstantiated() {
		aplicarSeAVazia();
	}

	/** @return true quando a seed foi aplicada nesta chamada */
	public boolean aplicarSeAVazia() {
		Boolean aplicada = transacao.execute(estado -> {
			if (solicitacoes.count() > 0) {
				return false;
			}
			Map<String, Categoria> categoriasPorCodigo = categorias.findAll().stream()
					.collect(Collectors.toMap(Categoria::getCodigo, Function.identity()));
			Map<String, StatusSolicitacao> statusPorCodigo = status.findAll().stream()
					.collect(Collectors.toMap(StatusSolicitacao::getCodigo, Function.identity()));

			for (SolicitacaoSeed seed : SeedSolicitacoes.gerar()) {
				Solicitacao solicitacao = new Solicitacao(
						seed.protocol(),
						categoriasPorCodigo.get(seed.categoryId()),
						seed.address(),
						seed.reference(),
						seed.description(),
						seed.name(),
						seed.email(),
						seed.timeline().getFirst().occurredAt());
				for (EventoSeed evento : seed.timeline()) {
					solicitacao.registrarEvento(statusPorCodigo.get(evento.status()), evento.occurredAt(), evento.note());
				}
				// Uma gravação por vez preserva a ordem de inserção (IDs crescentes).
				solicitacoes.saveAndFlush(solicitacao);
			}
			return true;
		});
		if (Boolean.TRUE.equals(aplicada)) {
			log.info("Seed de desenvolvimento aplicada: {} solicitações.", SeedSolicitacoes.gerar().size());
		}
		return Boolean.TRUE.equals(aplicada);
	}
}
