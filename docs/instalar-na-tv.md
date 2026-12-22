# Instalar na TV

É preciso um computador na mesma rede da TV, com o [Android platform-tools](https://developer.android.com/tools/releases/platform-tools).

## Na TV

1. Em Configurações > Meu Fire TV > Sobre, clique sete vezes no nome do aparelho.
2. Em Meu Fire TV > Opções do desenvolvedor, ligue a **Depuração ADB**.
3. Em Sobre > Rede, anote o endereço IP.

## No computador

Troque `IP_DA_TV` pelo endereço anotado. Na primeira conexão, aceite o aviso que aparece na TV.

```
adb connect IP_DA_TV:5555
adb install -r app-debug.apk
adb shell pm grant io.github.ericvalter.firetvhome.debug android.permission.WRITE_SECURE_SETTINGS
adb shell am start -n io.github.ericvalter.firetvhome.debug/io.github.ericvalter.firetvhome.MainActivity
```

A versão oficial usa `io.github.ericvalter.firetvhome`, sem `.debug`.

## Ligar o botão Home

No launcher, abra **Ajustes (engrenagem) > Usar o botão Home**.

## Conferir

- [ ] Home, dentro de outro app, abre o launcher.
- [ ] Home, com o launcher já aberto, não mostra a tela da Amazon.
- [ ] Ajustes (engrenagem) > Abrir a tela da Amazon abre e permanece nela.
- [ ] Depois de reiniciar a TV, o launcher aparece sozinho.
- [ ] Depois de tirar da tomada, também.
- [ ] Os lados do controle deslizam a fileira, com o app selecionado sempre no centro.
- [ ] Ajustes (engrenagem) > Escolher aplicativos muda o que aparece na tela inicial.

Se o Home não funcionar ou demorar, este comando mostra o que a TV informou ao app e em quantos milissegundos a tela abriu:

```
adb logcat -d -s HomeButtonService
```

A linha `Tecla Home recebida` só aparece se a TV entregar a tecla Home ao app.

## Desfazer

Desligue em **Ajustes (engrenagem) > Não usar o botão Home**, ou desinstale:

```
adb uninstall io.github.ericvalter.firetvhome.debug
```

A tela da Amazon nunca é removida, então ela volta sozinha.
