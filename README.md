# BlockUnknownCalls - Android Call Blocker

Um aplicativo Android moderno desenvolvido em Kotlin para o **Android 13 (API 33)**, focado em privacidade e produtividade. O app filtra chamadas recebidas, permitindo apenas números presentes na lista de contatos do usuário ou em uma Whitelist manual, bloqueando ou silenciando spams de forma automática.

## 🚀 Funcionalidades

- **Filtro Inteligente:** Identifica se o número está na agenda do dispositivo.
- **Whitelist Personalizada:** Permite adicionar exceções manualmente ou a partir de chamadas bloqueadas.
- **Bloqueio por DDD:** Recusa sempre as chamadas dos DDDs escolhidos (exceto contatos e whitelist), com opção de bloquear só esses DDDs.
- **Histórico de Bloqueios:** Lista as chamadas interceptadas para consulta posterior.
- **Modos de Operação:**
    - **Block:** Rejeita a chamada imediatamente (sinal de ocupado).
    - **Mute:** A chamada chega sem som, e ainda dá para atender.
- **Atualização automática:** Ao abrir, procura versão nova nos [Releases](https://github.com/luizotcunha/BlockUnknown-Calls/releases/latest), baixa e confere o APK; basta tocar em "Atualizar".
- **Notificações em Tempo Real:** Avisa o usuário sempre que uma ação de bloqueio for executada.

## 🛠 Tecnologias e APIs

- **Linguagem:** [Kotlin](https://kotlinlang.org/)
- **Android SDK:** API 33 (Android 13)
- **Componentes:**
    - `CallScreeningService`: API nativa para interceptação e filtragem de chamadas.
    - `RoleManager`: Gerenciamento de papéis (Roles) do sistema para definir o app como filtro padrão.
    - `SharedPreferences`: Persistência de dados para configurações e histórico.
    - `NotificationManager`: Sistema de notificações para Android 13+.

Arquitetura, regras de bloqueio e armadilhas estão em [CLAUDE.md](CLAUDE.md).

## 📋 Pré-requisitos

Para rodar o projeto, você precisará de:
- Android Studio Jellyfish ou superior.
- Dispositivo físico ou Emulador rodando **Android 13+**.
- Conexão USB para depuração habilitada.

## 🔄 Publicar uma versão

1. Suba `versionCode` e `versionName` em `app/build.gradle.kts` e faça o commit no `main`.
2. Rode `scripts/publicar.sh "novidades"`: envia o `main` e a tag, e cria o Release com o APK.

O app só encontra Releases com tag `vX.Y` e APK `vX.Y.apk`, assinado com a mesma chave das versões anteriores (`~/.android/debug.keystore`; guarde uma cópia).
