# JARVIS — AI Music Player 🤖🎵

Aplicativo Android de música com interface futurista e assistente por voz/texto.

## Recursos atuais
- Busca de músicas por nome ou artista dentro do JARVIS.
- Resultados com capa, título e artista.
- Prévia de áudio reproduzida dentro do próprio app (quando fornecida pelo catálogo).
- Player de arquivos de áudio locais.
- Play e pause.
- Comandos de voz em português para pesquisar, tocar, pausar e continuar.
- Respostas faladas com TextToSpeech.
- Microfone ativado somente quando a pessoa toca no botão.
- Tela de conexão do Spotify com login OAuth 2.0 + PKCE em Custom Tab.
- Lista de playlists privadas/públicas e músicas curtidas dentro do JARVIS (conforme permissões liberadas pela conta).

## Sobre as prévias
A busca usa o catálogo público de músicas da Apple/iTunes e reproduz as prévias disponibilizadas por ele. Essas prévias são trechos curtos, não músicas completas. Para tocar faixas completas por streaming, será necessário integrar um serviço que ofereça essa reprodução com autorização/licença adequada.

## Configurar o Spotify
1. Crie um aplicativo no [Spotify Developer Dashboard](https://developer.spotify.com/dashboard).
2. Copie o **Client ID** (não use Client Secret no APK).
3. Nas configurações do aplicativo Spotify, adicione exatamente este Redirect URI: `com.jarvis.music://spotify-callback`.
4. Abra JARVIS → **Spotify • Minha biblioteca**, cole o Client ID e toque em **Entrar com Spotify**.
5. Autorize as permissões solicitadas. O login usa OAuth com PKCE e abre uma aba segura do navegador; o JARVIS não recebe sua senha.

A integração usa endpoints oficiais da Spotify Web API. A reprodução completa continua sendo feita pelo Spotify; esta tela importa e exibe os dados da biblioteca.

## Tecnologias
- Kotlin
- Jetpack Compose
- Android Media3 (ExoPlayer)
- Coil para capas
- Android SpeechRecognizer e TextToSpeech

## Compilar
Abra o projeto no Android Studio com Android SDK 35 instalado ou execute:

```bash
./gradlew assembleDebug
```

O APK fica em `app/build/outputs/apk/debug/app-debug.apk`.

## Privacidade
O reconhecimento de voz só começa quando a pessoa toca no botão do microfone. A busca de músicas envia o termo pesquisado ao catálogo público para encontrar resultados.
