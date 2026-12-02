package br.com.cidadeemdia.api.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Categoria oficial de solicitação. Somente leitura: os registros vêm da migration V2. */
@Entity
@Table(name = "categoria")
public class Categoria {

	@Id
	@Column(name = "id_categoria")
	private Long id;

	/** Código estável usado no contrato da API (ex.: "buracos-vias"). */
	@Column(name = "codigo", nullable = false, unique = true)
	private String codigo;

	@Column(name = "nome_categoria", nullable = false)
	private String nome;

	protected Categoria() {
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
