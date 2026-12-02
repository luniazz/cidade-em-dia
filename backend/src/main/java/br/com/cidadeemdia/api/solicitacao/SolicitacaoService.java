package br.com.cidadeemdia.api.solicitacao;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import br.com.cidadeemdia.api.config.TempoConfig;
import br.com.cidadeemdia.api.dominio.Categoria;
import br.com.cidadeemdia.api.dominio.CategoriaRepository;
import br.com.cidadeemdia.api.dominio.StatusSolicitacao;
import br.com.cidadeemdia.api.dominio.StatusSolicitacaoRepository;
import br.com.cidadeemdia.api.erro.ProtocoloEmConflitoException;
import br.com.cidadeemdia.api.erro.SolicitacaoNaoEncontradaException;
import br.com.cidadeemdia.api.erro.ValidacaoException;
import br.com.cidadeemdia.api.solicitacao.dto.AtualizarStatusRequest;
import br.com.cidadeemdia.api.solicitacao.dto.CriarSolicitacaoRequest;
import br.com.cidadeemdia.api.solicitacao.dto.SolicitacaoAdminResponse;
import br.com.cidadeemdia.api.solicitacao.dto.SolicitacaoPublicaResponse;

/**
 * Regras de negócio das solicitações. Equivale ao requestService do frontend,
 * agora com persistência real.
 */
@Service
public class SolicitacaoService {

	/** Tentativas de cadastro quando cadastros simultâneos disputam o mesmo protocolo. */
	static final int TENTATIVAS_PROTOCOLO = 3;

	private static final String RESTRICAO_PROTOCOLO_UNICO = "uk_solicitacao_protocolo";

	private final SolicitacaoRepository solicitacoes;
	private final CategoriaRepository categorias;
	private final StatusSolicitacaoRepository status;
	private final TransactionTemplate transacao;
	private final Clock clock;

	public SolicitacaoService(
			SolicitacaoRepository solicitacoes,
			CategoriaRepository categorias,
			StatusSolicitacaoRepository status,
			PlatformTransactionManager transactionManager,
			Clock clock) {
		this.solicitacoes = solicitacoes;
		this.categorias = categorias;
		this.status = status;
		this.transacao = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<SolicitacaoAdminResponse> listarAdmin() {
		return solicitacoes.findAllComHistorico().stream().map(SolicitacaoMapper::admin).toList();
	}

	@Transactional(readOnly = true)
	public SolicitacaoPublicaResponse buscarPublica(String protocolo) {
		return SolicitacaoMapper.publica(buscarEntidade(protocolo));
	}

	@Transactional(readOnly = true)
	public SolicitacaoAdminResponse buscarAdmin(String protocolo) {
		return SolicitacaoMapper.admin(buscarEntidade(protocolo));
	}

	/**
	 * Registra uma nova solicitação com status "recebida" e um evento inicial.
	 *
	 * Os dados são validados antes de calcular o protocolo. Cada tentativa roda
	 * em uma transação própria: se outro cadastro simultâneo gravar o mesmo
	 * protocolo, a restrição UNIQUE do banco rejeita a gravação e a sequência
	 * é recalculada.
	 */
	public SolicitacaoPublicaResponse criar(CriarSolicitacaoRequest corpo) {
		CriarSolicitacaoRequest dados = corpo != null
				? corpo
				: new CriarSolicitacaoRequest(null, null, null, null, null, null);
		Map<String, String> erros = ValidadorSolicitacao.validar(
				dados, codigo -> categorias.findByCodigo(codigo).isPresent());
		if (!erros.isEmpty()) {
			throw new ValidacaoException(erros);
		}

		for (int tentativa = 1;; tentativa++) {
			try {
				return transacao.execute(estado -> criarNaTransacao(dados));
			} catch (DataIntegrityViolationException e) {
				if (!violouProtocoloUnico(e)) {
					throw e;
				}
				if (tentativa >= TENTATIVAS_PROTOCOLO) {
					throw new ProtocoloEmConflitoException();
				}
			}
		}
	}

	/**
	 * Acrescenta um evento ao histórico. Não há restrição de transição.
	 *
	 * Mesmo status sem observação não altera nada e devolve o registro atual,
	 * como no frontend: a interface não deve simular uma alteração que não
	 * ocorreu.
	 */
	@Transactional
	public SolicitacaoAdminResponse registrarHistorico(String protocolo, AtualizarStatusRequest corpo) {
		AtualizarStatusRequest dados = corpo != null ? corpo : new AtualizarStatusRequest(null, null);
		String codigoStatus = ValidadorSolicitacao.aparar(dados.status());
		StatusSolicitacao novoStatus = status.findByCodigo(codigoStatus)
				.orElseThrow(() -> new ValidacaoException(Map.of("status", "Selecione um status válido.")));

		Solicitacao solicitacao = buscarEntidade(protocolo);
		String observacao = ValidadorSolicitacao.opcional(dados.note());
		boolean mesmoStatus = novoStatus.getId().equals(solicitacao.getStatusAtual().getId());

		if (mesmoStatus && observacao == null) {
			return SolicitacaoMapper.admin(solicitacao);
		}

		solicitacao.registrarEvento(novoStatus, instanteDoEvento(solicitacao), observacao);
		solicitacoes.flush();
		return SolicitacaoMapper.admin(solicitacao);
	}

	private SolicitacaoPublicaResponse criarNaTransacao(CriarSolicitacaoRequest dados) {
		Instant agora = agora();
		int ano = agora.atZone(TempoConfig.FUSO_PADRAO).getYear();
		int sequencia = Protocolo.proximaSequencia(
				solicitacoes.findMaiorProtocoloEntre(Protocolo.inicioDoAno(ano), Protocolo.fimDoAno(ano)), ano);

		Categoria categoria = categorias.findByCodigo(ValidadorSolicitacao.aparar(dados.categoryId()))
				.orElseThrow(() -> new ValidacaoException(Map.of("categoryId", "Selecione uma categoria.")));
		StatusSolicitacao recebida = status.findByCodigo(StatusSolicitacao.RECEBIDA)
				.orElseThrow(() -> new IllegalStateException("Status inicial ausente no banco."));

		Solicitacao solicitacao = new Solicitacao(
				Protocolo.formatar(ano, sequencia),
				categoria,
				ValidadorSolicitacao.aparar(dados.address()),
				ValidadorSolicitacao.opcional(dados.reference()),
				ValidadorSolicitacao.aparar(dados.description()),
				ValidadorSolicitacao.opcional(dados.name()),
				ValidadorSolicitacao.opcional(dados.email()),
				agora);
		solicitacao.registrarEvento(recebida, agora, null);

		solicitacoes.saveAndFlush(solicitacao);
		return SolicitacaoMapper.publica(solicitacao);
	}

	private Solicitacao buscarEntidade(String protocolo) {
		String normalizado = Protocolo.normalizar(protocolo);
		if (Protocolo.interpretar(normalizado).isEmpty()) {
			throw new SolicitacaoNaoEncontradaException(protocolo);
		}
		return solicitacoes.findByProtocoloComHistorico(normalizado)
				.orElseThrow(() -> new SolicitacaoNaoEncontradaException(protocolo));
	}

	/** Instante atual em UTC, limitado a milissegundos. */
	private Instant agora() {
		return Instant.now(clock).truncatedTo(ChronoUnit.MILLIS);
	}

	/**
	 * Instante do novo evento. Nunca anterior ao último evento, para manter a
	 * timeline cronológica mesmo se o relógio do servidor retroceder.
	 */
	private Instant instanteDoEvento(Solicitacao solicitacao) {
		Instant agora = agora();
		return solicitacao.getHistorico().stream()
				.map(HistoricoStatus::getDataHora)
				.max(Instant::compareTo)
				.filter(ultimo -> ultimo.isAfter(agora))
				.orElse(agora);
	}

	private static boolean violouProtocoloUnico(DataIntegrityViolationException e) {
		String mensagem = e.getMostSpecificCause().getMessage();
		return mensagem != null && mensagem.toLowerCase(Locale.ROOT).contains(RESTRICAO_PROTOCOLO_UNICO);
	}
}
