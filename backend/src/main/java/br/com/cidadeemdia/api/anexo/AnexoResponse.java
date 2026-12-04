package br.com.cidadeemdia.api.anexo;

/**
 * Metadados devolvidos após o envio da foto. Não inclui o ID interno nem a
 * referência/caminho do arquivo no servidor.
 */
public record AnexoResponse(String fileName, String contentType, long size) {
}
