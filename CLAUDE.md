# Fire TV Home

Launcher para Fire TV (Fire OS 7 e 8). Aparelho de referência: Fire OS 8.1.8.6, Android 11, 32 bits.

- Textos da tela, documentação, comentários e nomes de testes em português. Identificadores em inglês.
- Verificar com `./gradlew test :app:lintDebug :app:assembleDebug`. Os testes gravam telas em `app/build/screenshots`; olhe as imagens depois de mudar a interface.
- Nos testes de tela, use foco e tecla OK (`pressOk`), não `performClick`: os componentes de TV ignoram toque.
- Regras sem Android ficam em `domain`. O código do botão Home fica só em `home/`.
- Tudo precisa ser alcançável pelo controle remoto, com foco visível.
- Não subir `targetSdk` sem ler `docs/decisions/0003`.
- Commits e títulos de pull request com `feat:`, `fix:`, `docs:`, `chore:`, `test:` ou `refactor:`. `version.txt` e `CHANGELOG.md` são do release-please.
- Nunca versionar ROMs, BIOS ou a chave de versão oficial.
