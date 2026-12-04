package br.com.cidadeemdia.api.anexo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Metadados da foto de uma solicitação (tabela ANEXO). O conteúdo binário não
 * fica no banco: {@code referenciaArquivo} aponta para o arquivo gravado por
 * {@link ArmazenamentoAnexos}. A restrição UNIQUE em ID_SOLICITACAO garante no
 * máximo um anexo por solicitação.
 */
@Entity
@Table(name = "anexo")
public class Anexo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id_anexo")
	private Long id;

	@Column(name = "id_solicitacao", nullable = false, unique = true)
	private Long idSolicitacao;

	@Column(name = "nome_arquivo", nullable = false, length = 150)
	private String nomeArquivo;

	@Column(name = "tipo_arquivo", nullable = false, length = 50)
	private String tipoArquivo;

	@Column(name = "tamanho_arquivo", nullable = false)
	private Long tamanhoArquivo;

	@Column(name = "referencia_arquivo", nullable = false, length = 255)
	private String referenciaArquivo;

	protected Anexo() {
	}

	public Anexo(Long idSolicitacao, String nomeArquivo, String tipoArquivo, long tamanhoArquivo,
			String referenciaArquivo) {
		this.idSolicitacao = idSolicitacao;
		this.nomeArquivo = nomeArquivo;
		this.tipoArquivo = tipoArquivo;
		this.tamanhoArquivo = tamanhoArquivo;
		this.referenciaArquivo = referenciaArquivo;
	}

	public Long getId() {
		return id;
	}

	public Long getIdSolicitacao() {
		return idSolicitacao;
	}

	public String getNomeArquivo() {
		return nomeArquivo;
	}

	public String getTipoArquivo() {
		return tipoArquivo;
	}

	public long getTamanhoArquivo() {
		return tamanhoArquivo;
	}

	public String getReferenciaArquivo() {
		return referenciaArquivo;
	}
}
