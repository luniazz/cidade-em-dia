package br.com.cidadeemdia.api.anexo;

import java.nio.charset.StandardCharsets;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Foto opcional da solicitação, identificada pelo protocolo. Público como o
 * restante de /api/solicitacoes: a tela pública de detalhes já exibe a foto.
 */
@RestController
@RequestMapping("/api/solicitacoes/{protocolo}/anexo")
public class AnexoController {

	private final AnexoService service;

	public AnexoController(AnexoService service) {
		this.service = service;
	}

	/** Envio em multipart/form-data, com o arquivo na parte "file". */
	@PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<AnexoResponse> enviar(@PathVariable String protocolo,
			@RequestParam(name = AnexoService.CAMPO, required = false) MultipartFile arquivo) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.enviar(protocolo, arquivo));
	}

	@GetMapping
	public ResponseEntity<byte[]> buscar(@PathVariable String protocolo) {
		ConteudoAnexo anexo = service.buscar(protocolo);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(anexo.tipo()))
				.contentLength(anexo.conteudo().length)
				.lastModified(anexo.gravadoEm())
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.inline().filename(anexo.nomeArquivo(), StandardCharsets.UTF_8).build()
								.toString())
				// Impede o navegador de reinterpretar o conteúdo como outro tipo.
				.header("X-Content-Type-Options", "nosniff")
				.cacheControl(CacheControl.noCache())
				.body(anexo.conteudo());
	}
}
