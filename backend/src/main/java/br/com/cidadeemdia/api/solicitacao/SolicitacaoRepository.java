package br.com.cidadeemdia.api.solicitacao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SolicitacaoRepository extends JpaRepository<Solicitacao, Long> {

	/**
	 * Todas as solicitações com histórico, em ordem de inserção (ID crescente).
	 * O frontend usa essa ordem como desempate estável ao ordenar por data.
	 */
	@Query("""
			select distinct s from Solicitacao s
			join fetch s.categoria
			join fetch s.statusAtual
			left join fetch s.historico h
			left join fetch h.status
			order by s.id
			""")
	List<Solicitacao> findAllComHistorico();

	@Query("""
			select s from Solicitacao s
			join fetch s.categoria
			join fetch s.statusAtual
			left join fetch s.historico h
			left join fetch h.status
			where s.protocolo = :protocolo
			""")
	Optional<Solicitacao> findByProtocoloComHistorico(@Param("protocolo") String protocolo);

	boolean existsByProtocolo(String protocolo);

	/** ID interno da solicitação, sem carregar a entidade (usado pelos anexos). */
	@Query("select s.id from Solicitacao s where s.protocolo = :protocolo")
	Optional<Long> findIdPorProtocolo(@Param("protocolo") String protocolo);

	/**
	 * Maior protocolo dentro do intervalo informado (ex.: de "HGV-2026-00000"
	 * a "HGV-2026-99999"). Como o formato tem largura fixa com zeros à
	 * esquerda, a ordem alfabética coincide com a numérica.
	 *
	 * Usa intervalo em vez de LIKE: o Hibernate gera "LIKE ? ESCAPE ''", e no
	 * Oracle (e no H2 em modo Oracle) a string vazia equivale a NULL, o que
	 * faria a comparação nunca encontrar registros.
	 */
	@Query("select max(s.protocolo) from Solicitacao s where s.protocolo between :inicio and :fim")
	Optional<String> findMaiorProtocoloEntre(@Param("inicio") String inicio, @Param("fim") String fim);
}
