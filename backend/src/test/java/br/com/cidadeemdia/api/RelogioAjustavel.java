package br.com.cidadeemdia.api;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Relógio de teste com instante ajustável, para testes determinísticos de data e protocolo. */
public class RelogioAjustavel extends Clock {

	private volatile Instant instante;

	public RelogioAjustavel(Instant instante) {
		this.instante = instante;
	}

	public void ajustar(String instanteIso) {
		this.instante = Instant.parse(instanteIso);
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return this;
	}

	@Override
	public Instant instant() {
		return instante;
	}
}
