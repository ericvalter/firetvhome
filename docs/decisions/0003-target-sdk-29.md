# 3. targetSdk 29

Data: 2026-12-22

**Contexto:** a partir do nível 30, o Android esconde os outros apps instalados e restringe a leitura de pastas. Um launcher precisa listar apps, e a etapa de jogos vai ler uma pasta de ROMs.

**Decisão:** manter `targetSdk` em 29 e desligar o aviso de lint, que é uma exigência da Play Store.

**Consequência:** o app é instalado direto na TV e não pode ser publicado na Play Store.
