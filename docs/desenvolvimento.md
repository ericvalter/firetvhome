# Desenvolvimento e versões

## Caminho de uma mudança

1. Abra uma issue com o que muda e por quê.
2. Crie um branch e um pull request ligado à issue, com uma mudança só.
3. A Verificação precisa passar: testes, lint e compilação.
4. Faça o merge com **squash**. O título segue o padrão abaixo.
5. O release-please abre um pull request de versão. O merge dele cria a tag, o `CHANGELOG.md` e o APK assinado.

| Prefixo | Uso | Efeito na versão |
|---|---|---|
| `feat:` | Novidade | 0.1.0 para 0.2.0 |
| `fix:` | Correção | 0.1.0 para 0.1.1 |
| `docs:`, `chore:`, `test:`, `refactor:` | Sem efeito para quem usa | Nenhum |

Escolhas difíceis de desfazer ganham um arquivo em `docs/decisions`.

## Preparar as versões oficiais (uma vez)

Em Settings > Actions > General, marque **Allow GitHub Actions to create and approve pull requests**.

Crie a chave e guarde uma cópia fora do GitHub. Sem ela, a TV recusa atualizações e o app precisa ser reinstalado.

```
keytool -genkeypair -keystore release.jks -alias firetvhome -keyalg RSA -keysize 2048 -validity 10950
```

Em Settings > Secrets and variables > Actions, cadastre:

| Segredo | Valor |
|---|---|
| `KEYSTORE_BASE64` | O arquivo `release.jks` em base64 |
| `KEYSTORE_PASSWORD` | A senha do arquivo |
| `KEY_ALIAS` | `firetvhome` |
| `KEY_PASSWORD` | A senha da chave |

A chave `app/debug.keystore` é pública de propósito e só assina APKs de teste.
