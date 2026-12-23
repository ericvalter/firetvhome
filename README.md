# Fire TV Home

Tela inicial própria para o Fire TV com Fire OS 7 ou 8: só os apps escolhidos e botão Home, sem anúncios, e uma área de jogos retrô que abre no RetroArch.

- [Instalar na TV](docs/instalar-na-tv.md)
- [Fotos no fundo](docs/fotos.md)
- [Jogos retrô](docs/jogos.md)
- [Limite de tempo](docs/limite-de-tempo.md)
- [Desenvolvimento e versões](docs/desenvolvimento.md)
- [Decisões do projeto](docs/decisions)

## Partes do código

| Pasta | Conteúdo |
|---|---|
| `domain/` | Regras em Kotlin puro, sem Android |
| `app/.../apps` | Apps instalados e escolhidos |
| `app/.../games` | Pasta de jogos e abertura no RetroArch |
| `app/.../home` | Captura do botão Home |
| `app/.../limit` | Contagem do tempo de TV e bloqueio |
| `app/.../remote` | Página do limite de tempo para o celular |
| `app/.../photos` | Leitura e troca das fotos de fundo |
| `app/.../ui` | Telas |

## Compilar

Requer JDK 21 e o Android SDK.

```
./gradlew test :app:lintDebug :app:assembleDebug
```

Os testes gravam imagens das telas em `app/build/screenshots`.
