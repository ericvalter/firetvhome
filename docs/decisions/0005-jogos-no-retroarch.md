# 5. Jogos abertos no RetroArch

Data: 2026-12-22

**Contexto:** emular consoles dentro do launcher seria outro projeto. O RetroArch já faz isso e aceita que outro app abra um jogo direto.

**Decisão:** o launcher lista os arquivos da pasta `ROMs` e chama a tela de jogo do RetroArch com os mesmos dados que ele usa ao abrir pelo ícone, conferidos no código da versão 1.22.2. A pasta define o console. Reabrir o mesmo jogo continua de onde parou; abrir outro encerra o anterior.

**Consequência:** o launcher não consegue ver quais núcleos estão instalados, porque eles ficam na área privada do RetroArch. Uma versão nova do RetroArch pode mudar essa chamada, que fica isolada em `domain/RetroArch.kt` e `games/GameLauncher.kt`. PS2 fica de fora, por ser pesado demais para o aparelho.
