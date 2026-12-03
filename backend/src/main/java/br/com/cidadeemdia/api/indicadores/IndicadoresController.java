package br.com.cidadeemdia.api.indicadores;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Indicadores públicos da Home: somente dados agregados. */
@RestController
@RequestMapping("/api/indicadores")
public class IndicadoresController {

	private final IndicadoresService service;

	public IndicadoresController(IndicadoresService service) {
		this.service = service;
	}

	@GetMapping
	public IndicadoresResponse indicadores() {
		return service.calcular();
	}
}
