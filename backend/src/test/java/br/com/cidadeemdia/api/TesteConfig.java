package br.com.cidadeemdia.api;

import java.time.Instant;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Substitui o relógio real por um ajustável nos testes de integração. */
@TestConfiguration
public class TesteConfig {

	@Bean
	@Primary
	public RelogioAjustavel relogioAjustavel() {
		return new RelogioAjustavel(Instant.parse("2026-12-02T15:00:00.000Z"));
	}
}
