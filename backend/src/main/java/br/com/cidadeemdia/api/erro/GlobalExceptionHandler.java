package br.com.cidadeemdia.api.erro;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Converte exceções em respostas {@link ApiError}. Detalhes técnicos (stack
 * trace, SQL, nomes de classes) nunca são enviados ao cliente.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(ValidacaoException.class)
	public ResponseEntity<ApiError> validacao(ValidacaoException e) {
		return ResponseEntity.status(e.getStatus())
				.body(new ApiError(e.getCodigo(), e.getMessage(), e.getCampos()));
	}

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ApiError> negocio(ApiException e) {
		return ResponseEntity.status(e.getStatus()).body(new ApiError(e.getCodigo(), e.getMessage()));
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiError> corpoInvalido(HttpMessageNotReadableException e) {
		return ResponseEntity.badRequest()
				.body(new ApiError("invalid-body", "O corpo da requisição não é um JSON válido."));
	}

	@ExceptionHandler(HttpMediaTypeNotSupportedException.class)
	public ResponseEntity<ApiError> tipoNaoSuportado(HttpMediaTypeNotSupportedException e) {
		String mensagem = e.getSupportedMediaTypes().contains(MediaType.MULTIPART_FORM_DATA)
				? "Envie o arquivo no formato multipart/form-data."
				: "Envie os dados no formato JSON.";
		return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
				.body(new ApiError("unsupported-media-type", mensagem));
	}

	/**
	 * Envio maior que o limite do multipart (spring.servlet.multipart.*),
	 * rejeitado antes de chegar ao serviço de anexos.
	 */
	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ApiError> arquivoGrandeDemais(MaxUploadSizeExceededException e) {
		return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
				.body(new ApiError("file-too-large", "A imagem deve ter no máximo 5 MB."));
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ApiError> rotaInexistente(NoResourceFoundException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND)
				.body(new ApiError("not-found", "Recurso não encontrado."));
	}

	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<ApiError> metodoNaoSuportado(HttpRequestMethodNotSupportedException e) {
		return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
				.body(new ApiError("method-not-allowed", "Operação não permitida para este recurso."));
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiError> inesperado(Exception e) {
		log.error("Erro inesperado ao processar a requisição", e);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(new ApiError("internal-error", "Não foi possível concluir a operação agora. Tente novamente."));
	}
}
