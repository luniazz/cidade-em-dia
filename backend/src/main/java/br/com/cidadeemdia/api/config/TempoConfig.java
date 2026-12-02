package br.com.cidadeemdia.api.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Relógio e fuso horário da aplicação.
 *
 * O relógio é um bean para que os testes possam fixar o instante atual. O fuso
 * America/Sao_Paulo é usado apenas onde existe significado civil: a data de
 * abertura exibida ("date") e o ano do protocolo. Instantes são sempre UTC.
 */
@Configuration
public class TempoConfig {

	public static final ZoneId FUSO_PADRAO = ZoneId.of("America/Sao_Paulo");

	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}
}
