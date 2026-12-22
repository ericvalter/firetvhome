# Fotos no fundo

Com a TV parada na tela inicial por 30 segundos, ou logo depois de ligar, as fotos aparecem em tela cheia e trocam a cada 20 segundos. Qualquer tecla traz os apps de volta, e a foto continua trocando atrás deles.

## Enviar pelo Windows

1. Na pasta **Imagens** do computador, crie uma pasta chamada `FireTVHome` e coloque as fotos nela.
2. No PowerShell, na pasta do `adb`, com a TV já conectada:

```
.\adb push "$([Environment]::GetFolderPath('MyPictures'))\FireTVHome" /sdcard/Pictures/
.\adb shell pm grant io.github.ericvalter.firetvhome.debug android.permission.READ_EXTERNAL_STORAGE
```

3. Aperte Home na TV. Em Ajustes aparece quantas fotos foram encontradas.

Prefira JPG na horizontal. Fotos em pé aparecem inteiras, com as laterais desfocadas.

## Tirar fotos

Apagar no computador não apaga na TV. Para recomeçar do zero, este comando apaga todas as fotos dessa pasta da TV:

```
.\adb shell rm -r /sdcard/Pictures/FireTVHome
```
