package com.jarvis.music

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class MusicProviderOption(
    val id: String,
    val title: String,
    val status: String,
    val detail: String
)

class MusicServicesActivity : ComponentActivity() {
    private var selectedProvider by mutableStateOf("local")
    private val prefs by lazy { getSharedPreferences("jarvis_music_settings", MODE_PRIVATE) }

    private val providers = listOf(
        MusicProviderOption(
            "local", "Arquivos locais", "DISPONÍVEL",
            "Reproduz arquivos de áudio escolhidos no armazenamento do celular."
        ),
        MusicProviderOption(
            "spotify", "Spotify", "LOGIN DISPONÍVEL",
            "A tela de login já existe. O acesso à biblioteca depende das regras e permissões da sua conta e do app Spotify."
        ),
        MusicProviderOption(
            "youtube", "YouTube / YouTube Music", "INTEGRAÇÃO PENDENTE",
            "A API oficial do YouTube permite consultar vídeos e playlists, mas não oferece uma API pública de reprodução do catálogo do YouTube Music."
        ),
        MusicProviderOption(
            "apple", "Apple Music", "INTEGRAÇÃO PENDENTE",
            "A Apple oferece MusicKit para Android, incluindo acesso autorizado à biblioteca e reprodução. Ainda precisa ser integrado ao JARVIS."
        ),
        MusicProviderOption(
            "tidal", "TIDAL", "INTEGRAÇÃO PENDENTE",
            "O TIDAL oferece API e SDK Android. A reprodução precisa usar o player oficial do SDK e respeitar as permissões da conta."
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedProvider = prefs.getString("active_provider", "local") ?: "local"

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF070B14)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "SERVIÇOS DE MÚSICA",
                            color = Color(0xFF65D9FF),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Escolha qual serviço ficará selecionado no JARVIS.",
                            color = Color(0xFF9EACC2)
                        )

                        providers.forEach { provider ->
                            Card(
                                onClick = {
                                    selectedProvider = provider.id
                                    prefs.edit().putString("active_provider", provider.id).apply()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selectedProvider == provider.id)
                                        Color(0xFF20344D) else Color(0xFF111B2B)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedProvider == provider.id,
                                        onClick = {
                                            selectedProvider = provider.id
                                            prefs.edit().putString("active_provider", provider.id).apply()
                                        }
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(provider.title, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(provider.status, color = Color(0xFF65D9FF), style = MaterialTheme.typography.labelSmall)
                                        Text(provider.detail, color = Color(0xFF9EACC2), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        if (selectedProvider == "spotify") {
                            Button(
                                onClick = { startActivity(Intent(this@MusicServicesActivity, SpotifyActivity::class.java)) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Conectar / abrir Spotify")
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            "A seleção é salva no aparelho. Por enquanto, a conexão de biblioteca implementada é a do Spotify; os outros serviços aparecem aqui como opções, mas ainda precisam de integração antes de funcionarem dentro do player.",
                            color = Color(0xFF9EACC2),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = { finish() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Voltar ao JARVIS")
                        }
                    }
                }
            }
        }
    }
}
