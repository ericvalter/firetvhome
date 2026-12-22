# Jogos retrô

O cartão **Jogos** mostra os consoles que têm jogos na TV e abre cada jogo no [RetroArch](https://www.retroarch.com). Os jogos (ROMs) são seus e ficam só na TV, nunca neste repositório.

## 1. Instalar o RetroArch

O Fire TV Stick 4K usa apps de 32 bits. Baixe o [RetroArch_ra32.apk](https://buildbot.libretro.com/stable/1.22.2/android/RetroArch_ra32.apk) e, no PowerShell, na pasta do `adb`, com a TV conectada:

```
.\adb install -r "$HOME\Downloads\RetroArch_ra32.apk"
.\adb shell pm grant com.retroarch.ra32 android.permission.READ_EXTERNAL_STORAGE
.\adb shell pm grant com.retroarch.ra32 android.permission.WRITE_EXTERNAL_STORAGE
.\adb shell am start -n com.retroarch.ra32/com.retroarch.browser.mainmenu.MainMenuActivity
```

## 2. Instalar os núcleos

O núcleo é a parte do RetroArch que imita cada console. O botão OK do controle do Fire TV não funciona no menu do RetroArch 1.22.2, então a instalação é pelo PowerShell:

```
foreach ($n in "snes9x","pcsx_rearmed","mupen64plus_next_gles3","genesis_plus_gx","fbneo") {
  $f = "${n}_libretro_android.so"
  Invoke-WebRequest -UseBasicParsing "https://buildbot.libretro.com/nightly/android/latest/armeabi-v7a/$f.zip" -OutFile "$env:TEMP\$f.zip"
  Expand-Archive "$env:TEMP\$f.zip" "$env:TEMP\nucleos" -Force
  .\adb push "$env:TEMP\nucleos\$f" /sdcard/Download/
  .\adb shell am force-stop com.retroarch.ra32
  .\adb shell am start -n com.retroarch.ra32/com.retroarch.browser.debug.CoreSideloadActivity --es LIBRETRO "/sdcard/Download/$f"
  Start-Sleep 10
}
.\adb shell am force-stop com.retroarch.ra32
```

| Console | Pasta | Núcleo | Arquivos |
|---|---|---|---|
| Super Nintendo | `snes` | Snes9x | `.sfc`, `.smc`, `.fig`, `.swc`, `.zip` |
| PlayStation | `ps1` | PCSX ReARMed | `.cue` com `.bin`, `.chd`, `.pbp`, `.m3u` |
| Nintendo 64 | `n64` | Mupen64Plus-Next GLES3 | `.z64`, `.n64`, `.v64`, `.zip` |
| Mega Drive | `megadrive` | Genesis Plus GX | `.md`, `.gen`, `.smd`, `.bin`, `.zip` |
| Arcade | `arcade` | FinalBurn Neo | `.zip`, com o nome original |

O nome do núcleo precisa ser esse, porque é ele que o launcher chama. No Nintendo 64, o desempenho varia por jogo.

## 3. Enviar os jogos

Na pasta **Documentos** do computador, crie `ROMs` e, dentro dela, uma pasta por console, como na tabela. Depois:

```
.\adb push "$([Environment]::GetFolderPath('MyDocuments'))\ROMs" /sdcard/
```

Um pendrive com a mesma pasta `ROMs` também é lido.

### PlayStation em `.img.ecm`

O RetroArch não abre `.ecm`. No PC, o script `tools/converter-ps1.ps1` transforma `.ccd` + `.img.ecm` em `.bin` + `.cue`, em Documentos\ROMs\PS1. Os originais não mudam.

```powershell
powershell -ExecutionPolicy Bypass -File tools\converter-ps1.ps1 -Nome "Nome do jogo"
```

A liberação vale só para essa execução. Envie os dois arquivos para `/sdcard/ROMs/PS1`.

## 4. Controles

Em Configurações > Controles e dispositivos Bluetooth > Controles de jogos, adicione o controle. Com a TV em inglês, o caminho é Remotes & Bluetooth Devices > Game Controllers > Add New Game Controllers.

Os GameSir Cyclone 2 e Nova Lite têm três modos Bluetooth, escolhidos com o controle desligado. No Fire TV, o Cyclone 2 conectou com **A + Home**; com **B + Home**, ficou preso no pareamento. Os outros casos ainda não foram confirmados:

| Botões | Luz | Nome na TV | Perfil no RetroArch |
|---|---|---|---|
| **A + Home** | Amarela | GameSir | Só o deste repositório |
| **B + Home** | Azul | Wireless Controller | Tem |
| **Y + Home** | Vermelha ou azul | Pro Controller | Tem |

A luz fixa indica conexão com algum aparelho, que pode ser o celular ou o PC. Desligue o Bluetooth deles antes de parear.

**Se ficar preso no pareamento**, olhe a luz do controle. Piscando devagar, ele procura um aparelho antigo e a TV não o vê. Segure **Home + Share** por 2 segundos, até piscar rápido, e escolha o controle na TV. Isso resolveu com o Cyclone 2. No Nova Lite, o manual indica **Home + Capture** por 3 segundos.

### Perfis dos controles

O RetroArch não traz perfil para os GameSir, e o do controle do Fire TV tem o botão OK errado. Os perfis corrigidos ficam em `retroarch/autoconfig` e vão dentro do APK. Ao abrir o cartão **Jogos**, o launcher os copia para a pasta `RetroArch` da TV e indica essa pasta em `RetroArch/firetvhome.cfg`, sem mexer nos outros ajustes do arquivo. Perfis editados na TV com o mesmo nome são substituídos.

O `firetvhome.cfg` vale só para jogos abertos pelo launcher. Aberto pelo próprio ícone, o RetroArch usa outra configuração, que o Fire OS não deixa outro app alterar, e ignora esses perfis.

Com o Cyclone 2, no Mega Man X, **A** pula e **X** atira. Os nomes seguem a posição do botão, não a letra: o **A** da GameSir fica onde é o **B** do Super Nintendo. Na tela de título, só o direcional e o Start respondem.

O Super Bomberman 5 funcionou na TV com o Cyclone 2 e o Nova Lite juntos. O primeiro controle a apertar um botão no jogo vira o jogador 1.

Use o Cyclone 2 também para navegar durante o jogo. Pelo código do RetroArch, tocar no controle da TV pode passar o Cyclone 2 para jogador 2.

Para descobrir o que um controle novo envia, aperte os botões na tela inicial de uma versão de teste e rode:

```
.\adb logcat -d -s Controle
```

## 5. Imagem do PlayStation

O launcher abre os jogos de PlayStation com o dobro da resolução, os pixels suavizados e sem o pontilhado das cores. O Tony Hawk 3 rodou liso assim na TV. Para comparar ou voltar atrás, abra a engrenagem e use **Imagem do PlayStation**. A troca vale ao abrir o jogo de novo, e ele recomeça.

Os outros consoles ficam com os pixels nítidos. O launcher grava essa escolha antes de cada jogo, em `RetroArch/firetvhome.cfg` e `RetroArch/firetvhome-opcoes.cfg`, por cima do que for mudado no menu do RetroArch.

## Se o RetroArch abrir uma tela vazia, só com o título

Falta a permissão de armazenamento. Feche o RetroArch com o comando abaixo e repita os três últimos comandos do passo 1:

```
.\adb shell am force-stop com.retroarch.ra32
```

## Se um jogo não abrir

Tela preta costuma ser núcleo que falta: repita o passo 2. Este comando mostra o que o RetroArch recebeu:

```
.\adb logcat -d -s RetroArch
```
