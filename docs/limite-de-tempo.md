# Limite de tempo

Um tempo único para a TV, somando todos os aplicativos e jogos.

## Ligar

Abra **Ajustes (engrenagem) > Limite de tempo**, crie uma senha de 4 números e ligue **Limitar o tempo de TV**. É a mesma permissão do botão Home; se ela faltar, veja [Instalar na TV](instalar-na-tv.md).

Esquerda e direita mudam cada valor. As mudanças valem ao sair da tela.

## O que acontece

- Conta o tempo com qualquer aplicativo aberto. A nossa tela inicial e o descanso de tela não contam.
- Avisa quando faltam 5 minutos e quando falta 1.
- Quando o tempo acaba, ou fora do horário permitido, a TV volta para a tela inicial e fica coberta. A senha libera 15 minutos, 30 minutos, 1 hora ou o resto do dia.
- O uso zera à meia-noite.
- Com **Pedir senha nas configurações do Fire TV** ligado, elas também pedem a senha.

## Se a TV ficar presa ou a senha for esquecida

Pelo computador, este comando desliga o limite e apaga a senha. As regras ficam guardadas.

```
adb shell am broadcast -n io.github.ericvalter.firetvhome.debug/io.github.ericvalter.firetvhome.limit.ResetLimitReceiver
```

Mantenha a Depuração ADB ligada na TV. Se o comando não resolver, desinstalar o app também remove o bloqueio:

```
adb uninstall io.github.ericvalter.firetvhome.debug
```

## Conferir na TV

- [ ] Em **Até**, escolher um horário que já passou e sair da tela bloqueia na hora.
- [ ] O comando de emergência tira o bloqueio.
- [ ] Netflix, YouTube, Spotify e um jogo param quando a TV bloqueia.
- [ ] Home, Voltar, segurar Home e a Alexa não passam do bloqueio.
- [ ] Reiniciar a TV não devolve o tempo usado.
- [ ] As configurações do Fire TV pedem a senha.
- [ ] O aviso aparece por cima de um vídeo.

`adb logcat -d -s TimeLimitService` mostra quando e por que bloqueou.
