package br.com.cidadeemdia.api.solicitacao;

import java.time.Instant;

import br.com.cidadeemdia.api.dominio.StatusSolicitacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Evento do histórico de uma solicitação (tabela HISTORICO_STATUS). Imutável após criado. */
@Entity
@Table(name = "historico_status")
public class HistoricoStatus {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_historico")
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "id_solicitacao", nullable = false)
	private Solicitacao solicitacao;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "id_status", nullable = false)
	private StatusSolicitacao status;

	@Column(name = "data_hora", nullable = false)
	private Instant dataHora;

	@Lob
	@Column(name = "observacao")
	private String observacao;

	protected HistoricoStatus() {
	}

	HistoricoStatus(Solicitacao solicitacao, StatusSolicitacao status, Instant dataHora, String observacao) {
		this.solicitacao = solicitacao;
		this.status = status;
		this.dataHora = dataHora;
		this.observacao = observacao;
	}

	public Long getId() {
		return id;
	}

	public StatusSolicitacao getStatus() {
		return status;
	}

	public Instant getDataHora() {
		return dataHora;
	}

	/** Pode ser null: evento sem observação. */
	public String getObservacao() {
		return observacao;
	}
}
