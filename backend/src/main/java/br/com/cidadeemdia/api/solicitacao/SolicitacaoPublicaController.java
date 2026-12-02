package br.com.cidadeemdia.api.solicitacao;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.cidadeemdia.api.solicitacao.dto.CriarSolicitacaoRequest;
import br.com.cidadeemdia.api.solicitacao.dto.SolicitacaoPublicaResponse;

/**
 * Endpoints públicos (cidadão, com ou sem login). Nunca devolvem nome ou
 * e-mail do solicitante. Não existe listagem pública de solicitações.
 */
@RestController
@RequestMapping("/api/solicitacoes")
public class SolicitacaoPublicaController {

	private final SolicitacaoService service;

	public SolicitacaoPublicaController(SolicitacaoService service) {
		this.service = service;
	}

	@PostMapping
	public ResponseEntity<SolicitacaoPublicaResponse> criar(@RequestBody CriarSolicitacaoRequest dados) {
		SolicitacaoPublicaResponse criada = service.criar(dados);
		return ResponseEntity.created(URI.create("/api/solicitacoes/" + criada.protocol())).body(criada);
	}

	@GetMapping("/{protocolo}")
	public SolicitacaoPublicaResponse buscar(@PathVariable String protocolo) {
		return service.buscarPublica(protocolo);
	}
}
