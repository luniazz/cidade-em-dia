package br.com.cidadeemdia.api.dominio;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StatusSolicitacaoRepository extends JpaRepository<StatusSolicitacao, Long> {

	Optional<StatusSolicitacao> findByCodigo(String codigo);
}
