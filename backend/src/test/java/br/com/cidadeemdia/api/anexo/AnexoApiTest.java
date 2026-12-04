package br.com.cidadeemdia.api.anexo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

import br.com.cidadeemdia.api.TesteConfig;

@SpringBootTest
@ActiveProfiles("test")
@Import(TesteConfig.class)
class AnexoApiTest {

	/** Diretório de arquivos exclusivo desta classe; a pasta "fora" detecta escrita fora dele. */
	private static final Path RAIZ = criarDiretorioTemporario();
	private static final Path DIRETORIO = RAIZ.resolve("anexos");

	private static final byte[] PNG = bytes(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13, 'I', 'H', 'D', 'R');
	private static final byte[] JPEG = bytes(0xFF, 0xD8, 0xFF, 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0);
	private static final byte[] WEBP = bytes('R', 'I', 'F', 'F', 26, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' ');

	@DynamicPropertySource
	static void diretorioDeAnexos(DynamicPropertyRegistry registro) {
		registro.add("cidade-em-dia.anexos.diretorio", DIRETORIO::toString);
	}

	@Autowired
	private WebApplicationContext contexto;

	@Autowired
	private JdbcTemplate jdbc;

	private MockMvc mvc;

	private String protocolo;

	@BeforeEach
	void preparar() throws Exception {
		mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
		jdbc.update("DELETE FROM anexo");
		jdbc.update("DELETE FROM historico_status");
		jdbc.update("DELETE FROM solicitacao");
		limparDiretorio();
		protocolo = criarSolicitacao();
	}

	@AfterAll
	static void removerDiretorio() throws IOException {
		try (Stream<Path> caminhos = Files.walk(RAIZ)) {
			caminhos.sorted((a, b) -> b.compareTo(a)).forEach(p -> p.toFile().delete());
		}
	}

	// --- envios válidos -------------------------------------------------------

	@Test
	void aceitaJpeg() throws Exception {
		enviar(protocolo, arquivo("foto.jpg", "image/jpeg", JPEG))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.fileName").value("foto.jpg"))
				.andExpect(jsonPath("$.contentType").value("image/jpeg"))
				.andExpect(jsonPath("$.size").value(JPEG.length));
		assertThat(arquivosNoDiretorio()).singleElement().asString().endsWith(".jpg");
	}

	@Test
	void aceitaPng() throws Exception {
		enviar(protocolo, arquivo("foto.png", "image/png", PNG))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.contentType").value("image/png"))
				.andExpect(jsonPath("$.size").value(PNG.length));
		assertThat(arquivosNoDiretorio()).singleElement().asString().endsWith(".png");
	}

	@Test
	void aceitaWebp() throws Exception {
		enviar(protocolo, arquivo("foto.webp", "image/webp", WEBP))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.contentType").value("image/webp"));
		assertThat(arquivosNoDiretorio()).singleElement().asString().endsWith(".webp");
	}

	@Test
	void bancoGuardaSomenteMetadadosEReferencia() throws Exception {
		enviar(protocolo, arquivo("buraco na rua.png", "image/png", PNG)).andExpect(status().isCreated());

		Map<String, Object> linha = jdbc.queryForMap("""
				SELECT a.nome_arquivo, a.tipo_arquivo, a.tamanho_arquivo, a.referencia_arquivo
				FROM anexo a JOIN solicitacao s ON s.id_solicitacao = a.id_solicitacao
				WHERE s.protocolo = ?
				""", protocolo);
		assertThat(linha.get("NOME_ARQUIVO")).isEqualTo("buraco na rua.png");
		assertThat(linha.get("TIPO_ARQUIVO")).isEqualTo("image/png");
		assertThat(((Number) linha.get("TAMANHO_ARQUIVO")).longValue()).isEqualTo(PNG.length);
		String referencia = (String) linha.get("REFERENCIA_ARQUIVO");
		assertThat(referencia).matches("[0-9a-f-]{36}\\.png");
		assertThat(Files.readAllBytes(DIRETORIO.resolve(referencia))).isEqualTo(PNG);
	}

	@Test
	void respostaNaoExpoeIdInternoNemCaminhoDoServidor() throws Exception {
		String corpo = enviar(protocolo, arquivo("foto.png", "image/png", PNG))
				.andReturn().getResponse().getContentAsString();
		Map<String, Object> json = JsonPath.read(corpo, "$");
		assertThat(json).containsOnlyKeys("fileName", "contentType", "size");
		String referencia = jdbc.queryForObject("SELECT referencia_arquivo FROM anexo", String.class);
		assertThat(corpo).doesNotContain(referencia).doesNotContain(DIRETORIO.toString());
	}

	@Test
	void protocoloEmMinusculasEncontraASolicitacao() throws Exception {
		enviar(protocolo.toLowerCase(), arquivo("foto.png", "image/png", PNG)).andExpect(status().isCreated());
		mvc.perform(get("/api/solicitacoes/{p}/anexo", protocolo.toLowerCase())).andExpect(status().isOk());
	}

	// --- validações -----------------------------------------------------------

	@Test
	void rejeitaArquivoVazio() throws Exception {
		enviar(protocolo, arquivo("foto.png", "image/png", new byte[0]))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("validation-failed"))
				.andExpect(jsonPath("$.fields.file").value("A imagem selecionada está vazia."));
		assertNenhumAnexoGravado();
	}

	@Test
	void rejeitaArquivoAcimaDe5MiB() throws Exception {
		byte[] grande = Arrays.copyOf(PNG, 5 * 1024 * 1024 + 1);
		enviar(protocolo, arquivo("grande.png", "image/png", grande))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.file").value("A imagem deve ter no máximo 5 MB."));
		assertNenhumAnexoGravado();
	}

	@Test
	void aceitaArquivoComExatamente5MiB() throws Exception {
		byte[] limite = Arrays.copyOf(PNG, 5 * 1024 * 1024);
		enviar(protocolo, arquivo("limite.png", "image/png", limite))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.size").value(5 * 1024 * 1024));
	}

	@Test
	void rejeitaMimeNaoPermitido() throws Exception {
		for (String mime : List.of("image/gif", "application/pdf", "text/html", "image/svg+xml")) {
			enviar(protocolo, arquivo("arquivo", mime, PNG))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.fields.file").value("Selecione uma imagem nos formatos JPG, PNG ou WebP."));
		}
		assertNenhumAnexoGravado();
	}

	@Test
	void rejeitaConteudoQueNaoCorrespondeAoMimeDeclarado() throws Exception {
		// Texto disfarçado de PNG, e um JPEG real declarado como PNG.
		enviar(protocolo, arquivo("falso.png", "image/png", "<script>alert(1)</script>".getBytes()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.file", containsString("não corresponde")));
		enviar(protocolo, arquivo("trocado.png", "image/png", JPEG))
				.andExpect(status().isBadRequest());
		assertNenhumAnexoGravado();
	}

	@Test
	void rejeitaEnvioSemArquivo() throws Exception {
		mvc.perform(multipart(HttpMethod.PUT, "/api/solicitacoes/{p}/anexo", protocolo).param("outro", "x"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.file").value("Selecione uma imagem para enviar."));
	}

	@Test
	void rejeitaEnvioQueNaoEhMultipart() throws Exception {
		mvc.perform(put("/api/solicitacoes/{p}/anexo", protocolo).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.message").value("Envie o arquivo no formato multipart/form-data."));
	}

	// --- solicitação inexistente / ausência de anexo -----------------------

	@Test
	void solicitacaoInexistenteResponde404() throws Exception {
		enviar("HGV-2026-09999", arquivo("foto.png", "image/png", PNG))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("not-found"));
		mvc.perform(get("/api/solicitacoes/{p}/anexo", "HGV-2026-09999"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("not-found"));
		assertNenhumAnexoGravado();
	}

	@Test
	void solicitacaoSemAnexoResponde404() throws Exception {
		mvc.perform(get("/api/solicitacoes/{p}/anexo", protocolo))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("attachment-not-found"))
				.andExpect(jsonPath("$.message").value("Esta solicitação não possui foto."));
	}

	// --- recuperação ----------------------------------------------------------

	@Test
	void recuperaConteudoTipoETamanho() throws Exception {
		enviar(protocolo, arquivo("calçada.webp", "image/webp", WEBP)).andExpect(status().isCreated());

		mvc.perform(get("/api/solicitacoes/{p}/anexo", protocolo)
				.header(HttpHeaders.ACCEPT, "image/*, application/json"))
				.andExpect(status().isOk())
				.andExpect(content().contentType("image/webp"))
				.andExpect(content().bytes(WEBP))
				.andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, WEBP.length))
				.andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
				.andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
						containsString("filename*=UTF-8''cal%C3%A7ada.webp")))
				.andExpect(header().exists(HttpHeaders.LAST_MODIFIED))
				.andExpect(header().string("X-Content-Type-Options", "nosniff"));
	}

	// --- no máximo um anexo ---------------------------------------------------

	@Test
	void segundoEnvioNaoSubstituiAFotoExistente() throws Exception {
		enviar(protocolo, arquivo("primeira.png", "image/png", PNG)).andExpect(status().isCreated());

		enviar(protocolo, arquivo("segunda.jpg", "image/jpeg", JPEG))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("attachment-already-exists"));

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM anexo", Integer.class)).isEqualTo(1);
		assertThat(arquivosNoDiretorio()).hasSize(1);
		mvc.perform(get("/api/solicitacoes/{p}/anexo", protocolo))
				.andExpect(content().contentType("image/png"))
				.andExpect(content().bytes(PNG));
	}

	// --- nomes maliciosos -----------------------------------------------------

	@Test
	void nomeDoArquivoNaoDefineOCaminhoFisico() throws Exception {
		for (String nome : List.of("../../fora/passwd.png", "..\\..\\fora\\evil.png")) {
			String outro = criarSolicitacao();
			enviar(outro, arquivo(nome, "image/png", PNG)).andExpect(status().isCreated())
					.andExpect(jsonPath("$.fileName", not(containsString(".."))))
					.andExpect(jsonPath("$.fileName", not(containsString("/"))))
					.andExpect(jsonPath("$.fileName", not(containsString("\\"))));
		}

		assertThat(jdbc.queryForList("SELECT nome_arquivo FROM anexo ORDER BY id_anexo", String.class))
				.containsExactly("passwd.png", "evil.png");
		assertThat(arquivosNoDiretorio()).hasSize(2)
				.allSatisfy(nome -> assertThat(nome).matches("[0-9a-f-]{36}\\.png"));
		// Nada foi gravado fora do diretório configurado.
		try (Stream<Path> caminhos = Files.walk(RAIZ)) {
			assertThat(caminhos.filter(Files::isRegularFile))
					.allSatisfy(p -> assertThat(p.getParent()).isEqualTo(DIRETORIO));
		}
	}

	@Test
	void nomeVazioOuSoComCaminhoRecebeNomePadrao() throws Exception {
		enviar(protocolo, arquivo("../", "image/png", PNG))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.fileName").value(NomeArquivo.PADRAO));
	}

	// --- utilitários ----------------------------------------------------------

	private String criarSolicitacao() throws Exception {
		String corpo = mvc.perform(post("/api/solicitacoes").contentType(MediaType.APPLICATION_JSON).content("""
				{"categoryId":"buracos-vias","address":"Rua das Flores, 10","description":"Buraco grande na pista."}
				""")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(corpo, "$.protocol");
	}

	private ResultActions enviar(String protocoloAlvo, MockMultipartFile arquivo) throws Exception {
		return mvc.perform(multipart(HttpMethod.PUT, "/api/solicitacoes/{p}/anexo", protocoloAlvo).file(arquivo));
	}

	private static MockMultipartFile arquivo(String nome, String mime, byte[] conteudo) {
		return new MockMultipartFile("file", nome, mime, conteudo);
	}

	private void assertNenhumAnexoGravado() throws IOException {
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM anexo", Integer.class)).isZero();
		assertThat(arquivosNoDiretorio()).isEmpty();
	}

	private static List<String> arquivosNoDiretorio() throws IOException {
		if (!Files.isDirectory(DIRETORIO)) {
			return List.of();
		}
		try (Stream<Path> arquivos = Files.list(DIRETORIO)) {
			return arquivos.map(p -> p.getFileName().toString()).toList();
		}
	}

	private static void limparDiretorio() throws IOException {
		if (!Files.isDirectory(DIRETORIO)) {
			return;
		}
		try (Stream<Path> arquivos = Files.list(DIRETORIO)) {
			for (Path arquivo : arquivos.toList()) {
				Files.delete(arquivo);
			}
		}
	}

	private static Path criarDiretorioTemporario() {
		try {
			return Files.createTempDirectory("cidade-em-dia-anexos-");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static byte[] bytes(int... valores) {
		byte[] resultado = new byte[valores.length];
		for (int i = 0; i < valores.length; i++) {
			resultado[i] = (byte) valores[i];
		}
		return resultado;
	}
}
