-- Dados de domínio obrigatórios em todos os ambientes.
--
-- Os valores de CODIGO são o contrato com o frontend e correspondem exatamente
-- aos identificadores de src/domain/requests.ts e src/domain/auth.ts. Não os
-- altere sem migrar o frontend junto. Os IDs numéricos são internos.

INSERT INTO perfil_usuario (codigo, nome_perfil) VALUES ('cidadao', 'Cidadão');
INSERT INTO perfil_usuario (codigo, nome_perfil) VALUES ('atendente', 'Atendente');

INSERT INTO categoria (codigo, nome_categoria) VALUES ('buracos-vias', 'Buracos em vias');
INSERT INTO categoria (codigo, nome_categoria) VALUES ('iluminacao-publica', 'Iluminação pública');
INSERT INTO categoria (codigo, nome_categoria) VALUES ('descarte-irregular', 'Descarte irregular de resíduos');
INSERT INTO categoria (codigo, nome_categoria) VALUES ('poda-arvores', 'Poda de árvores');
INSERT INTO categoria (codigo, nome_categoria) VALUES ('sinalizacao', 'Sinalização');

INSERT INTO status_solicitacao (codigo, nome_status) VALUES ('recebida', 'Recebida');
INSERT INTO status_solicitacao (codigo, nome_status) VALUES ('analise', 'Em análise');
INSERT INTO status_solicitacao (codigo, nome_status) VALUES ('programada', 'Programada');
INSERT INTO status_solicitacao (codigo, nome_status) VALUES ('execucao', 'Em execução');
INSERT INTO status_solicitacao (codigo, nome_status) VALUES ('resolvida', 'Resolvida');
