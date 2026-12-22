# 4. Fotos de fundo guardadas na TV

Data: 2026-12-22

**Contexto:** a tela inicial mostra fotos da família. Elas são pessoais e não podem ir para o repositório nem para a internet.

**Decisão:** o app lê a pasta `Pictures/FireTVHome` da TV, para onde as fotos vão por ADB. Uma pasta pública sobrevive à reinstalação do app. Como o Android 11 não tem desfoque pronto, o app desfoca uma cópia pequena de cada foto.

**Consequência:** o app pede permissão de leitura, mas continua sem acesso à internet. A troca de foto espera os apps pararem de deslizar, para não travar a animação.
