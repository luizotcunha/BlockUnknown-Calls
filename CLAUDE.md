# BlockUnknown-Calls (Filtro de Chamadas)

App Android em Kotlin que recusa ou silencia chamadas de quem não está nos contatos.
Sem servidor e sem conta: tudo fica no aparelho. A internet só é usada para atualizar o app.
Interface, comentários, commits e notas de versão em português; nomes no código em inglês.

- Pacote `com.example.blockunknowncalls` (não mudar: seria outro app para o Android)
- minSdk 33, targetSdk/compileSdk 36, Java 11, AGP 9, Views com XML + Material 3 (sem Compose)

## Comandos

O `gradlew` não tem permissão de execução; use `sh`.

```bash
sh ./gradlew testDebugUnitTest assembleDebug lintDebug   # rodar antes de cada commit
scripts/publicar.sh "novidades"                          # publica a versão atual (ver abaixo)
```

## Estrutura

Código em `app/src/main/java/com/example/blockunknowncalls/`:

- `CallBlockerService.kt`: `CallScreeningService` chamado pelo sistema a cada chamada. Decide, responde, grava o histórico e notifica.
- `BlockerStore.kt`: único acesso às `SharedPreferences`, usado pelo serviço e pela tela.
- `PhoneNumbers.kt`: extrai o DDD e compara números. Lógica pura, com testes.
- `MainActivity.kt`: a tela, com quatro abas no mesmo layout, alternadas por visibilidade (`showTab`).
- `Release.kt`: lê a resposta do GitHub e diz se há versão nova. Lógica pura, com testes.
- `Updater.kt`: procura, baixa, confere o SHA-256 e instala a atualização.

Testes em `app/src/test/`. Lógica nova deve ficar em arquivos sem dependência do Android, para ser testada ali.

## Regra de decisão (`onScreenCall`)

Nesta ordem:

1. Chamada feita pelo usuário: passa.
2. Proteção desligada: passa.
3. Número de 3 a 5 dígitos ou 0800: passa. É proposital; o dono do app não quer bloquear 0800.
4. Em "Sempre permitidos" ou nos contatos: passa.
5. DDD bloqueado: **recusa sempre**, mesmo no modo Silenciar.
6. "Bloquear só estes DDDs" ligado e com lista não vazia: passa.
7. Demais desconhecidos e números privados: recusa ou silencia, conforme o modo.

## Armadilhas

- **`setSkipNotification(true)` só com `setDisallowCall(true)`.** Em chamada permitida ou silenciada o Android lança exceção, o serviço cai e o telefone toca.
- **Responder antes de gravar e notificar.** Se a resposta demorar mais de 5 s ou o serviço falhar, a chamada toca.
- **O serviço também recebe chamadas feitas** pelo usuário; elas não podem ir para o histórico.
- **Sem `READ_CONTACTS`**, o Android libera os contatos sem consultar o app. O que chega ao serviço já não é contato e deve ser bloqueado. O Android pode retirar essa permissão de apps pouco abertos.
- **Não usar `PhoneLookup`** para achar contatos: falha com formatos brasileiros e ignora o DDD. Usar `PhoneNumbers.sameNumber`.
- **55 é DDI e também DDD** (RS). `PhoneNumbers.ddd` decide pelo tamanho do número; há testes para isso.
- `sameNumber` compara os 8 últimos dígitos (ignora o 9º dígito e a operadora) e exige o mesmo DDD quando os dois têm.
- Chamadas de WhatsApp e similares normalmente não passam pelo filtro do sistema.

## Dados (`SharedPreferences` "Settings")

| Chave | Tipo | Conteúdo |
|---|---|---|
| `enabled` | boolean (true) | proteção ligada |
| `auto_block` | boolean (true) | true recusa, false silencia |
| `only_ddds` | boolean (false) | bloquear só os DDDs da lista |
| `blocked_ddds` | set | DDDs, ex.: `85` |
| `whitelist` | set | números sempre permitidos |
| `history_log` | set | `epochMillis;número` (número vazio = privado), até 200 |
| `history` | set | formato antigo, migrado ao ler |

Não renomear chaves sem migração: os aparelhos já instalados perderiam os dados.

## Visual

Segue o app Plano de Vida: azul `#1F5FBF`, cartões sem contorno com o título dentro e barra inferior.

- Abas: Início, Bloqueados, Listas, Ajustes.
- Cores em `values/colors.xml` e `values-night/colors.xml`, com os mesmos nomes nos dois. Nunca usar cor fixa no layout.
- Estilos `Block`, `BlockHeader`, `BlockTitle`, `Banner` e `TextAction` em `values/themes.xml`.
- Ícone adaptativo em vetor (`ic_launcher_foreground.xml`), sem PNG/WebP.
- Textos em `strings.xml`.

## Atualização automática

Ao abrir ou voltar ao app, no máximo a cada 6 h, o `Updater` consulta `/releases/latest`. Se houver versão maior, baixa o APK para o cache, confere o hash e mostra "Atualizar". Só instala com o toque do usuário, porque o Android fecha o app.

Para o app instalado encontrar uma versão:

- a tag é `vX.Y` e o arquivo é `vX.Y.apk`, com o mesmo nome da tag;
- `versionName` e `versionCode` são maiores que os anteriores;
- o APK é assinado com a mesma chave das versões anteriores.

A chave é a `~/.android/debug.keystore` da máquina do dono (os Releases são builds debug). Trocar a chave ou o tipo de assinatura impede a atualização de quem já instalou. Nunca colocar a chave no repositório.

## Publicar

1. Subir `versionCode` e `versionName` em `app/build.gradle.kts`.
2. Fazer o commit no `main`. O script exige a árvore limpa.
3. `scripts/publicar.sh "novidades"`: testa, compila, confere a assinatura, envia o `main` e a tag, e cria o Release público.

Publicar só quando o dono pedir: a versão chega a todos os aparelhos com o app.

## Testar chamadas no emulador

```bash
P=com.example.blockunknowncalls
adb shell pm grant $P android.permission.READ_CONTACTS
adb shell cmd role add-role-holder android.app.role.CALL_SCREENING $P
adb emu gsm call +5585911112222     # simula a ligação
adb shell dumpsys telephony.registry | grep mCallState   # após 1,5 s: 1 = tocando, 0 = recusada
adb emu gsm cancel +5585911112222
adb logcat -d -b crash              # o serviço pode cair sem nada aparecer na tela
adb shell run-as $P cat shared_prefs/Settings.xml
```

No modo Silenciar o estado também é 1; confirme no logcat por `silent ringing state`.
