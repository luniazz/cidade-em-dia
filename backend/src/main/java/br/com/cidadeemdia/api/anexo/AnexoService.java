package br.com.cidadeemdia.api.anexo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import br.com.cidadeemdia.api.erro.AnexoJaExisteException;
import br.com.cidadeemdia.api.erro.AnexoNaoEncontradoException;
import br.com.cidadeemdia.api.erro.SolicitacaoNaoEncontradaException;
import br.com.cidadeemdia.api.erro.ValidacaoException;
import br.com.cidadeemdia.api.solicitacao.Protocolo;
import br.com.cidadeemdia.api.solicitacao.SolicitacaoRepository;

/**
 * Foto opcional de uma solicitação, identificada externamente pelo protocolo.
 * Equivale ao attachmentService do frontend, com o arquivo no servidor e os
 * metadados na tabela ANEXO.
 *
 * Regra de no máximo uma foto por solicitação: o envio só cria. Se a
 * solicitação já tem foto, a resposta é 409 e a foto existente é preservada —
 * sem autenticação e com protocolos sequenciais, permitir substituição
 * deixaria qualquer pessoa trocar a foto de outra solicitação.
 */
@Service
public class AnexoService {

	/** 5 MiB, o mesmo limite do frontend (MAX_ATTACHMENT_SIZE_BYTES). */
	static final long TAMANHO_MAXIMO = 5L * 1024 * 1024;

	static final String CAMPO = "file";

	private final SolicitacaoRepository solicitacoes;
	private final AnexoRepository anexos;
	private final ArmazenamentoAnexos armazenamento;

	public AnexoService(SolicitacaoRepository solicitacoes, AnexoRepository anexos,
			ArmazenamentoAnexos armazenamento) {
		this.solicitacoes = solicitacoes;
		this.anexos = anexos;
		this.armazenamento = armazenamento;
	}

	public AnexoResponse enviar(String protocolo, MultipartFile arquivo) {
		Long idSolicitacao = idDaSolicitacao(protocolo);
		if (anexos.existsByIdSolicitacao(idSolicitacao)) {
			throw new AnexoJaExisteException();
		}

		TipoImagem tipo = validarDeclaracao(arquivo);
		byte[] conteudo = lerConteudo(arquivo);
		if (!tipo.conteudoCorresponde(conteudo)) {
			throw invalido("O conteúdo do arquivo não corresponde a uma imagem JPG, PNG ou WebP.");
		}

		String nome = NomeArquivo.normalizar(arquivo.getOriginalFilename());
		String referencia = armazenamento.gravar(conteudo, tipo.extensao());
		try {
			// Cada chamada ao repositório roda na própria transação: se a gravação
			// falhar, o arquivo recém-criado é removido para não ficar órfão.
			anexos.saveAndFlush(new Anexo(idSolicitacao, nome, tipo.mime(), conteudo.length, referencia));
		} catch (DataIntegrityViolationException e) {
			armazenamento.remover(referencia);
			// Outro envio simultâneo para a mesma solicitação venceu a disputa
			// pela restrição UNIQUE de ID_SOLICITACAO.
			if (anexos.existsByIdSolicitacao(idSolicitacao)) {
				throw new AnexoJaExisteException();
			}
			throw e;
		} catch (RuntimeException e) {
			armazenamento.remover(referencia);
			throw e;
		}
		return new AnexoResponse(nome, tipo.mime(), conteudo.length);
	}

	public ConteudoAnexo buscar(String protocolo) {
		Long idSolicitacao = idDaSolicitacao(protocolo);
		Anexo anexo = anexos.findByIdSolicitacao(idSolicitacao).orElseThrow(AnexoNaoEncontradoException::new);
		byte[] conteudo = armazenamento.ler(anexo.getReferenciaArquivo());
		return new ConteudoAnexo(conteudo, anexo.getTipoArquivo(), anexo.getNomeArquivo(),
				armazenamento.modificadoEm(anexo.getReferenciaArquivo()));
	}

	private Long idDaSolicitacao(String protocolo) {
		return solicitacoes.findIdPorProtocolo(Protocolo.normalizar(protocolo))
				.orElseThrow(() -> new SolicitacaoNaoEncontradaException(protocolo));
	}

	/** Mesma ordem e mesmas mensagens da validação do frontend (validateAttachmentFile). */
	private static TipoImagem validarDeclaracao(MultipartFile arquivo) {
		if (arquivo == null) {
			throw invalido("Selecione uma imagem para enviar.");
		}
		if (arquivo.isEmpty()) {
			throw invalido("A imagem selecionada está vazia.");
		}
		TipoImagem tipo = TipoImagem.porMime(arquivo.getContentType())
				.orElseThrow(() -> invalido("Selecione uma imagem nos formatos JPG, PNG ou WebP."));
		if (arquivo.getSize() > TAMANHO_MAXIMO) {
			throw invalido("A imagem deve ter no máximo 5 MB.");
		}
		return tipo;
	}

	private static byte[] lerConteudo(MultipartFile arquivo) {
		try {
			return arquivo.getBytes();
		} catch (IOException e) {
			throw new UncheckedIOException("Não foi possível ler o arquivo enviado", e);
		}
	}

	private static ValidacaoException invalido(String mensagem) {
		return new ValidacaoException(Map.of(CAMPO, mensagem));
	}
}
