package br.com.cidadeemdia.api.solicitacao;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import br.com.cidadeemdia.api.dominio.Categoria;
import br.com.cidadeemdia.api.dominio.StatusSolicitacao;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * Solicitação de zeladoria urbana (tabela SOLICITACAO).
 *
 * O histórico só cresce: {@link #registrarEvento} acrescenta um evento ao final
 * e atualiza o status atual, sem remover ou reescrever eventos anteriores.
 * Repetições e regressões de status são permitidas.
 *
 * A coluna ID_USUARIO existe no schema, mas ainda não é mapeada: o vínculo com
 * o cidadão autenticado será feito junto com a autenticação real.
 */
@Entity
@Table(name = "solicitacao")
public class Solicitacao {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_solicitacao")
	private Long id;

	@Column(name = "protocolo", nullable = false, unique = true, length = 20)
	private String protocolo;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "id_categoria", nullable = false)
	private Categoria categoria;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "id_status_atual", nullable = false)
	private StatusSolicitacao statusAtual;

	@Column(name = "endereco", nullable = false, length = 200)
	private String endereco;

	@Column(name = "ponto_referencia", length = 200)
	private String pontoReferencia;

	@Lob
	@Column(name = "descricao", nullable = false)
	private String descricao;

	@Column(name = "nome_solicitante", length = 100)
	private String nomeSolicitante;

	@Column(name = "email_solicitante", length = 150)
	private String emailSolicitante;

	@Column(name = "data_abertura", nullable = false)
	private Instant dataAbertura;

	@OneToMany(mappedBy = "solicitacao", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("dataHora ASC, id ASC")
	private List<HistoricoStatus> historico = new ArrayList<>();

	protected Solicitacao() {
	}

	/**
	 * Cria a solicitação sem eventos. Quem cria é responsável por registrar
	 * imediatamente o primeiro evento, que define o status atual.
	 */
	public Solicitacao(
			String protocolo,
			Categoria categoria,
			String endereco,
			String pontoReferencia,
			String descricao,
			String nomeSolicitante,
			String emailSolicitante,
			Instant dataAbertura) {
		this.protocolo = protocolo;
		this.categoria = categoria;
		this.endereco = endereco;
		this.pontoReferencia = pontoReferencia;
		this.descricao = descricao;
		this.nomeSolicitante = nomeSolicitante;
		this.emailSolicitante = emailSolicitante;
		this.dataAbertura = dataAbertura;
	}

	/** Acrescenta um evento ao histórico e passa a usá-lo como status atual. */
	public void registrarEvento(StatusSolicitacao status, Instant dataHora, String observacao) {
		historico.add(new HistoricoStatus(this, status, dataHora, observacao));
		this.statusAtual = status;
	}

	public Long getId() {
		return id;
	}

	public String getProtocolo() {
		return protocolo;
	}

	public Categoria getCategoria() {
		return categoria;
	}

	public StatusSolicitacao getStatusAtual() {
		return statusAtual;
	}

	public String getEndereco() {
		return endereco;
	}

	public String getPontoReferencia() {
		return pontoReferencia;
	}

	public String getDescricao() {
		return descricao;
	}

	public String getNomeSolicitante() {
		return nomeSolicitante;
	}

	public String getEmailSolicitante() {
		return emailSolicitante;
	}

	public Instant getDataAbertura() {
		return dataAbertura;
	}

	public List<HistoricoStatus> getHistorico() {
		return Collections.unmodifiableList(historico);
	}
}
