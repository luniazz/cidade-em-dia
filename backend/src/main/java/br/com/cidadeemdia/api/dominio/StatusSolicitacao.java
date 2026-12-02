package br.com.cidadeemdia.api.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Status oficial de uma solicitação. Somente leitura: os registros vêm da
 * migration V2. Não existem restrições de transição entre status.
 */
@Entity
@Table(name = "status_solicitacao")
public class StatusSolicitacao {

	/** Código do status inicial de toda nova solicitação. */
	public static final String RECEBIDA = "recebida";

	@Id
	@Column(name = "id_status")
	private Long id;

	/** Código estável usado no contrato da API (ex.: "analise"). */
	@Column(name = "codigo", nullable = false, unique = true)
	private String codigo;

	@Column(name = "nome_status", nullable = false)
	private String nome;

	protected StatusSolicitacao() {
	}

	public Long getId() {
		return id;
	}

	public String getCodigo() {
		return codigo;
	}

	public String getNome() {
		return nome;
	}
}
