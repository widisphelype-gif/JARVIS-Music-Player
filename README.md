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


## Inteligência artificial do JARVIS

O assistente por voz pode conversar usando um provedor de IA selecionado nas configurações:
- OpenAI (Responses API)
- Google Gemini (generateContent)
- Anthropic Claude (Messages API)

Abra **Ajustes → Configurar inteligência artificial**, escolha o provedor, informe a chave da API correspondente e salve. Os campos de modelo podem ser alterados para acompanhar os modelos liberados na conta de cada provedor.

As chaves são armazenadas localmente com Android EncryptedSharedPreferences. Isso protege os dados armazenados no aparelho, mas chamadas diretas do app não oferecem a mesma proteção de um servidor privado. Para uma publicação ampla, o recomendado é migrar as chamadas para um backend próprio, com autenticação, limites por usuário e chaves guardadas como segredos no servidor. Nunca coloque chaves no código-fonte ou no GitHub.

O uso das APIs pode gerar custos conforme a conta e o consumo. Verifique preços e limites com um responsável antes de ativar qualquer cobrança.

Documentação oficial:
- OpenAI: https://developers.openai.com/api/reference/overview
- Gemini: https://ai.google.dev/gemini-api/docs
- Claude: https://platform.claude.com/docs/en/api/overview


## JARVIS para PC (Windows e Linux)

A versão desktop fica em `desktop/` e usa Electron. Ela inclui:
- Player de arquivos locais e busca de prévias públicas.
- Controles de reprodução, playlists locais e atalhos de teclado.
- Equalizador com presets de graves, voz, agudos e flat.
- Assistente IA selecionável: OpenAI, Gemini ou Claude.
- Comandos por voz sob demanda, usando o reconhecimento disponível no sistema.
- Temas roxo, azul e verde.

### Gerar o aplicativo
Entre na pasta `desktop` e execute:

```bash
npm install
npm start
```

Para gerar o instalador:

```bash
npm run dist
```

O GitHub Actions também gera artefatos para Windows e Linux quando houver alterações em `desktop/`. A integração de Spotify, YouTube Music e TIDAL ainda não está habilitada na versão desktop. A busca pública reproduz apenas prévias disponibilizadas pelo catálogo. A chave da IA é guardada no armazenamento local do perfil do aplicativo; não use um computador compartilhado para salvar uma chave pessoal.


## Recursos avançados da versão desktop

- **Assistente IA avançado:** OpenAI, Gemini e Claude, personalidade selecionável e histórico local das últimas conversas.
- **Monitor do PC:** uso de CPU e RAM, memória usada, sistema operacional e dados de GPU/temperatura quando o hardware disponibilizar.
- **Modo JARVIS por voz:** reconhecimento sob demanda e tentativa de escuta contínua da palavra "Jarvis". O suporte depende do mecanismo de voz disponível no sistema e pode exigir internet/permissão do microfone.
- **Central de música:** arquivos locais, busca de prévias, playlists locais e equalizador.
- **Automações:** lembretes e rotinas rápidas enquanto o aplicativo estiver aberto.
- **Ferramentas pessoais:** notas e calendário local.
- **Controle do computador:** atalhos para abrir aplicativos permitidos e sites HTTP/HTTPS. O app não executa comandos arbitrários do terminal.

Notas, eventos, playlists e histórico ficam no perfil local do aplicativo. A chave de API também é armazenada localmente nesta versão; ela não é protegida por um cofre criptográfico do sistema. Use apenas em uma conta de computador confiável e não compartilhe o perfil com outras pessoas. Chamadas de IA podem gerar custos do provedor.
