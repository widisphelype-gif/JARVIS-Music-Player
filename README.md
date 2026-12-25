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

## Sobre as prévias
A busca usa o catálogo público de músicas da Apple/iTunes e reproduz as prévias disponibilizadas por ele. Essas prévias são trechos curtos, não músicas completas. Para tocar faixas completas por streaming, será necessário integrar um serviço que ofereça essa reprodução com autorização/licença adequada.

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
