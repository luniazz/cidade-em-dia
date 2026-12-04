package br.com.cidadeemdia.api.anexo;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AnexoRepository extends JpaRepository<Anexo, Long> {

	Optional<Anexo> findByIdSolicitacao(Long idSolicitacao);

	boolean existsByIdSolicitacao(Long idSolicitacao);
}
