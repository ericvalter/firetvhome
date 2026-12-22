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

## 4. Controles

Em Configurações > Controles e dispositivos Bluetooth > Controles de jogos, adicione o controle. Nos GameSir Cyclone 2 e Nova Lite, segure **A + Home** até a luz piscar em amarelo, que é o modo Android. A luz fica fixa quando o controle conecta. Com a TV em inglês, o caminho é Remotes & Bluetooth Devices > Game Controllers > Add New Game Controllers.

Se o Nova Lite não aparecer na lista, segure **Captura + Home** por 3 segundos para forçar o pareamento e reinicie a TV.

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
