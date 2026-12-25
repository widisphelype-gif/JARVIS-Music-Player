# Configurar a conexão do YouTube no JARVIS

A integração usa o login oficial do Google e a YouTube Data API v3. O app solicita somente o escopo de leitura `youtube.readonly`.

## 1. Ativar a API

1. Abra o Google Cloud Console.
2. Crie ou selecione um projeto.
3. Em APIs e serviços, abra a Biblioteca.
4. Ative **YouTube Data API v3**.

## 2. Criar o OAuth para Android

1. Configure a tela de consentimento OAuth.
2. Em Credenciais, crie um ID do cliente OAuth do tipo **Android**.
3. Use o nome de pacote `com.jarvis.music`.
4. Informe o SHA-1 do certificado que assina o APK que será instalado.
5. Se o app estiver em modo de teste, adicione sua conta Google como usuário de teste, se o Console solicitar.

Para ver o certificado da compilação local, execute:

```bash
./gradlew signingReport
```

Use o SHA-1 da variante que você realmente instala. Se trocar o certificado de assinatura, atualize o cliente OAuth no Google Cloud.

## 3. O que aparece no JARVIS

Depois de tocar em **Configurações → Entrar com Google**, autorizar o acesso e abrir a aba YouTube, o app pode consultar:

- Curtidas: vídeos que receberam gostei.
- Playlists: playlists criadas pela conta.
- Inscrições: canais seguidos.
- Perfil: nome do canal e estatísticas disponíveis.

Os resultados abrem no app oficial do YouTube ou no navegador. Esta integração ainda não reproduz vídeos dentro do JARVIS.

## Privacidade e limites

- A senha Google não é solicitada nem armazenada pelo JARVIS.
- O token de acesso fica somente em memória enquanto o app está aberto; ele não é salvo em arquivo.
- O botão de desconectar encerra a sessão local e limpa o token em cache.
- O app pede acesso de leitura, não permissão para editar o canal.
- Histórico de exibição não está incluído nesta primeira versão.
- A disponibilidade dos dados depende das permissões da conta e das regras/quota da API do YouTube.
