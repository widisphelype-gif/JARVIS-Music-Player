# JARVIS — AI Music Player 🤖🎵

Aplicativo Android de música com uma interface futurista e assistente por voz/texto.

## Primeira versão
- Player de áudio local usando Android Media3.
- Seleção de músicas pelo seletor de arquivos do Android.
- Play, pause e retomada.
- Comandos de voz em português com SpeechRecognizer.
- Respostas faladas com TextToSpeech.
- Comandos naturais: tocar, pausar, continuar, parar e perguntar o que está tocando.
- Indicador visível quando o microfone está ouvindo.
- Build de APK Debug pelo GitHub Actions.

## Tecnologias
- Kotlin
- Jetpack Compose
- Android Media3 (ExoPlayer)
- Android SpeechRecognizer e TextToSpeech

## Compilar
Abra o projeto no Android Studio com Android SDK 35 instalado ou execute:

```bash
./gradlew assembleDebug
```

O APK fica em `app/build/outputs/apk/debug/app-debug.apk`.

## Privacidade
O reconhecimento de voz só começa quando a pessoa toca no botão do microfone. O app não mantém o microfone ligado escondido.

## Próximas integrações
Spotify, YouTube e provedores de IA (Gemini/OpenAI) precisam de autenticação e integração próprias. As chaves secretas não devem ser colocadas diretamente no APK.
