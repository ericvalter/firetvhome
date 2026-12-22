# 1. Launcher próprio em Kotlin e Compose for TV

Data: 2026-12-22

**Contexto:** configurar um launcher pronto seria mais rápido, mas não daria controle sobre a tela nem sobre a integração com jogos.

**Decisão:** app próprio, em dois módulos. `domain` guarda regras testáveis sem Android; `app` guarda telas e integração com a TV. Um módulo de dados só entra quando houver dados que justifiquem.

**Consequência:** a manutenção é nossa. Aparelhos com Vega OS ficam de fora, porque não aceitam apps Android.
