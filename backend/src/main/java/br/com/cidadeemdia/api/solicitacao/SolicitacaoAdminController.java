package br.com.cidadeemdia.api.solicitacao;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.cidadeemdia.api.solicitacao.dto.AtualizarStatusRequest;
import br.com.cidadeemdia.api.solicitacao.dto.SolicitacaoAdminResponse;

/**
 * Endpoints da Área da Prefeitura. Todo o prefixo /api/admin/** será
 * restrito ao perfil Atendente quando o Spring Security for adicionado;
 * nesta etapa ainda não há autenticação.
 */
@RestController
@RequestMapping("/api/admin/solicitacoes")
public class SolicitacaoAdminController {

	private final SolicitacaoService service;

	public SolicitacaoAdminController(SolicitacaoService service) {
		this.service = service;
	}

	/** Todas as solicitações, em ordem de inserção. */
	@GetMapping
	public List<SolicitacaoAdminResponse> listar() {
		return service.listarAdmin();
	}

	@GetMapping("/{protocolo}")
	public SolicitacaoAdminResponse buscar(@PathVariable String protocolo) {
		return service.buscarAdmin(protocolo);
	}

	/** Acrescenta um evento ao histórico (novo status e/ou observação). */
	@PostMapping("/{protocolo}/historico")
	public SolicitacaoAdminResponse registrarHistorico(
			@PathVariable String protocolo, @RequestBody AtualizarStatusRequest dados) {
		return service.registrarHistorico(protocolo, dados);
	}
}
