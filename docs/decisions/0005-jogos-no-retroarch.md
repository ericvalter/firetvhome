# 5. Jogos abertos no RetroArch

Data: 2026-12-22

**Contexto:** emular consoles dentro do launcher seria outro projeto. O RetroArch já faz isso e aceita que outro app abra um jogo direto.

**Decisão:** o launcher lista os arquivos da pasta `ROMs` e chama a tela de jogo do RetroArch com os mesmos dados que ele usa ao abrir pelo ícone, conferidos no código da versão 1.22.2. A pasta define o console. Reabrir o mesmo jogo continua de onde parou.

**Troca de jogo:** com o RetroArch 1.22.2 aberto, `FLAG_ACTIVITY_CLEAR_TASK` deixa a tela preta. O registro da TV mostrou `Activity destroy timeout`: a tela antiga trava ao ser destruída. `killBackgroundProcesses` também não serve, porque o Fire OS o recusou com `Invalid packageName`. O launcher então usa o comportamento do próprio RetroArch: ao receber outro jogo, ele se encerra, o launcher volta para a frente e pede o jogo de novo. O RetroArch grava o progresso salvo no cartucho a cada 10 segundos.

**Configuração:** os jogos abertos pelo launcher usam `/sdcard/RetroArch/firetvhome.cfg`. A configuração original fica em `Android/data`, e na TV o `adb` recebeu `Permission denied` ali, então não havia como indicar a pasta dos perfis de controle. O launcher grava os perfis e essa indicação, o que exige a permissão de gravar no armazenamento. O custo é que ajustes feitos no RetroArch aberto pelo ícone não valem para esses jogos.

**Imagem do PlayStation:** o RetroArch só lê os ajustes ao abrir e pode regravar os arquivos ao fechar. Por isso o launcher os grava imediatamente antes de cada abertura, inclusive na nova tentativa. As opções dos núcleos ficam em um arquivo só, `firetvhome-opcoes.cfg`, para não depender da pasta que o RetroArch usaria. O custo é que a suavização da imagem não pode ser mudada pelo menu dele.

**Consequência:** o launcher não consegue ver quais núcleos estão instalados, porque eles ficam na área privada do RetroArch. Uma versão nova do RetroArch pode mudar essa chamada, que fica isolada em `domain/RetroArch.kt` e `games/GameLauncher.kt`. PS2 fica de fora, por ser pesado demais para o aparelho.
