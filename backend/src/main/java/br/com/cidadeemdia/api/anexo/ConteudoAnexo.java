package br.com.cidadeemdia.api.anexo;

import java.time.Instant;

/** Conteúdo e metadados de uma foto, para a resposta do GET. */
record ConteudoAnexo(byte[] conteudo, String tipo, String nomeArquivo, Instant gravadoEm) {
}
