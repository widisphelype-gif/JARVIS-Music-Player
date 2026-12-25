package com.jarvis.music

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable
internal fun JarvisModernScreen(
    player: androidx.media3.exoplayer.ExoPlayer,
    listeningStatus: String,
    searchStatus: String,
    musicResults: List<MusicTrack>,
    currentTrackName: String,
    isPlaying: Boolean,
    wakeWordEnabled: Boolean,
    noiseCancellationEnabled: Boolean,
    noiseCancellationStatus: String,
    onNoiseCancellationChanged: (Boolean) -> Unit,
    onListen: () -> Unit,
    onSearch: (String) -> Unit,
    onPlayTrack: (MusicTrack) -> Unit,
    onPickLocal: (android.net.Uri) -> Unit,
    onTogglePlayback: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onPickLocal(uri)
        }
    }
    val bg = Color(0xFF0D0E13)
    val panel = Color(0xFF191B24)
    val accent = Color(0xFFBDA7FF)
    val muted = Color(0xFFB8B7C5)
    val tabs = listOf("Início", "Buscar", "Biblioteca", "Stats", "Ajustes")
    MaterialTheme(colorScheme = darkColorScheme(primary = accent, secondary = Color(0xFF9FE2D5), background = bg, surface = panel)) {
        Scaffold(
            containerColor = bg,
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = onListen,
                    containerColor = if (wakeWordEnabled) accent else Color(0xFF302B40),
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.Mic, null) },
                    text = { Text(if (wakeWordEnabled) "JARVIS ativo" else "Falar com JARVIS") }
                )
            },
            bottomBar = {
                Column {
                    if (currentTrackName != "Nenhuma música selecionada") {
                        Row(
                            Modifier.fillMaxWidth().background(Color(0xFF252431)).clickable { detail = "player" }.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(accent, Color(0xFF594C80)))), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.MusicNote, null, tint = Color.White)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(currentTrackName, color = Color.White, maxLines = 1, fontWeight = FontWeight.SemiBold)
                                Text(if (isPlaying) "Tocando agora" else "Pausado", color = muted, style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = onTogglePlayback) { Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = accent) }
                        }
                    }
                    NavigationBar(containerColor = Color(0xFF15161D)) {
                        val icons = listOf(Icons.Default.Home, Icons.Default.Search, Icons.Default.LibraryMusic, Icons.Default.BarChart, Icons.Default.Settings)
                        tabs.forEachIndexed { index, label ->
                            NavigationBarItem(selected = tab == index && detail.isBlank(), onClick = { tab = index; detail = "" }, icon = { Icon(icons[index], null) }, label = { Text(label) })
                        }
                    }
                }
            }
        ) { insets ->
            Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 18.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (detail.isNotBlank()) detail.replaceFirstChar { it.uppercase() } else "JARVIS", style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Black)
                        Text(if (detail.isNotBlank()) "Sua experiência musical" else listOf("Sua música, do seu jeito", "Encontre sua próxima música", "Tudo que você salvou", "Seu resumo musical", "Personalize o JARVIS")[tab], color = muted)
                    }
                    Surface(shape = CircleShape, color = panel) { Icon(Icons.Default.GraphicEq, null, tint = accent, modifier = Modifier.padding(12.dp)) }
                }
                if (detail.isNotBlank()) {
                    TextButton(onClick = { detail = "" }) { Icon(Icons.Default.ArrowBack, null); Text(" Voltar") }
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when {
                        detail == "player" -> {
                            HeroCard(panel, accent, currentTrackName, "REPRODUZINDO AGORA")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {}) { Icon(Icons.Default.Shuffle, null, tint = muted) }
                                IconButton(onClick = onTogglePlayback, modifier = Modifier.size(64.dp).clip(CircleShape).background(accent)) { Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.Black) }
                                IconButton(onClick = {}) { Icon(Icons.Default.QueueMusic, null, tint = muted) }
                            }
                            ActionCard("Letras sincronizadas", "Área de letras da faixa atual", Icons.Default.Lyrics, panel) { detail = "lyrics" }
                            ActionCard("Fila de reprodução", "Organize o que vem a seguir", Icons.Default.QueueMusic, panel) { detail = "queue" }
                        }
                        detail == "lyrics" -> {
                            HeroCard(panel, accent, currentTrackName, "LETRAS")
                            Text("As letras dependem da disponibilidade do serviço conectado.", color = muted)
                            Text("Quando a fonte fornecer letras sincronizadas, elas aparecerão nesta tela.", color = Color.White)
                        }
                        detail == "queue" -> {
                            SectionTitle("Fila atual", muted)
                            Text(currentTrackName, color = Color.White)
                            Text("A fila completa será exibida quando houver uma lista de reprodução carregada.", color = muted)
                        }
                        detail.isBlank() && tab == 0 -> {
                            Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF292438)), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("ASSISTENTE PESSOAL", color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text("O que vamos ouvir hoje?", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                    Text(listeningStatus, color = Color(0xFFD5CDE7))
                                    Button(onClick = onListen, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Mic, null); Text("  Chamar JARVIS") }
                                }
                            }
                            SectionTitle("Explore por clima", muted)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Relaxar", "Energia", "Foco", "Tranquilo", "Animado").forEach { AssistChip(onClick = { query = it; tab = 1 }, label = { Text(it) }) }
                            }
                            SectionTitle("Acesso rápido", muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ActionTile("Pesquisar", Icons.Default.Search, panel, Modifier.weight(1f)) { tab = 1 }
                                ActionTile("Biblioteca", Icons.Default.LibraryMusic, panel, Modifier.weight(1f)) { tab = 2 }
                            }
                            if (currentTrackName != "Nenhuma música selecionada") {
                                SectionTitle("Continue ouvindo", muted)
                                ActionCard(currentTrackName, if (isPlaying) "Em reprodução" else "Pausado", Icons.Default.PlayCircle, panel) { detail = "player" }
                            }
                            SectionTitle("Descubra mais", muted)
                            ActionCard("Artistas", "Explore artistas das suas músicas", Icons.Default.Person, panel) { detail = "artists" }
                            ActionCard("Álbuns", "Veja álbuns e lançamentos", Icons.Default.Album, panel) { detail = "albums" }
                            ActionCard("Retrospectiva", "Seu ano em músicas", Icons.Default.AutoAwesome, panel) { detail = "recap" }
                        }
                        detail.isBlank() && tab == 1 -> {
                            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), singleLine = true, label = { Text("Música, artista ou álbum") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                            Button(onClick = { onSearch(query) }, enabled = query.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Search, null); Text("  Pesquisar") }
                            Text(searchStatus, color = muted, style = MaterialTheme.typography.bodySmall)
                            if (musicResults.isNotEmpty()) SectionTitle("Resultados", muted)
                            musicResults.forEach { track ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(panel).clickable { onPlayTrack(track) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(model = track.artworkUrl, contentDescription = "Capa", modifier = Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)))
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text(track.artist, color = muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                    }
                                    Icon(Icons.Default.PlayArrow, null, tint = accent)
                                }
                            }
                            SectionTitle("Explore", muted)
                            listOf("Artistas", "Álbuns", "Letras", "Estatísticas").forEachIndexed { i, s ->
                                ActionCard(s, "Abrir $s", listOf(Icons.Default.Person, Icons.Default.Album, Icons.Default.Lyrics, Icons.Default.BarChart)[i], panel) { detail = listOf("artists", "albums", "lyrics", "stats")[i] }
                            }
                        }
                        detail.isBlank() && tab == 2 -> {
                            SectionTitle("Sua coleção", muted)
                            ActionCard("Músicas curtidas", "Faixas que você marcou como favoritas", Icons.Default.Favorite, panel) { detail = "liked" }
                            ActionCard("Playlists", "Suas listas e coleções", Icons.Default.QueueMusic, panel) { detail = "playlists" }
                            ActionCard("Arquivos locais", "Músicas armazenadas no aparelho", Icons.Default.FolderOpen, panel) { picker.launch(arrayOf("audio/*")) }
                            ActionCard("Spotify", "Conectar e consultar sua biblioteca", Icons.Default.MusicNote, panel) { context.startActivity(Intent(context, SpotifyActivity::class.java)) }
                            ActionCard("Serviços de música", "Gerenciar fontes disponíveis", Icons.Default.LibraryMusic, panel) { context.startActivity(Intent(context, MusicServicesActivity::class.java)) }
                        }
                        (detail.isBlank() && tab == 3) || detail == "stats" -> {
                            SectionTitle("Seu resumo", muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatCard("Faixa atual", if (currentTrackName == "Nenhuma música selecionada") "—" else "1", panel, Modifier.weight(1f))
                                StatCard("Status", if (isPlaying) "Tocando" else "Parado", panel, Modifier.weight(1f))
                            }
                            Text("As estatísticas detalhadas serão calculadas a partir do histórico de reprodução do JARVIS.", color = muted)
                            ActionCard("Retrospectiva anual", "Resumo das músicas mais ouvidas", Icons.Default.AutoAwesome, panel) { detail = "recap" }
                        }
                        detail == "artists" || detail == "albums" || detail == "recap" || detail == "liked" || detail == "playlists" -> {
                            SectionTitle(when(detail) { "artists" -> "Artistas"; "albums" -> "Álbuns"; "recap" -> "Sua retrospectiva"; "liked" -> "Músicas curtidas"; else -> "Playlists" }, muted)
                            Text(when(detail) { "recap" -> "Seu resumo musical aparecerá aqui conforme o JARVIS registrar seu histórico."; "artists" -> "Artistas das fontes conectadas serão exibidos aqui."; "albums" -> "Álbuns disponíveis nas suas fontes serão exibidos aqui."; else -> "Conecte um serviço ou adicione músicas para preencher esta área." }, color = Color.White)
                            musicResults.take(10).forEach { track ->
                                ActionCard(track.title, track.artist, Icons.Default.MusicNote, panel) { onPlayTrack(track) }
                            }
                        }
                        else -> {
                            SectionTitle("Configurações", muted)
                            ActionCard("Serviços de música", "Spotify e outras fontes", Icons.Default.LibraryMusic, panel) { context.startActivity(Intent(context, MusicServicesActivity::class.java)) }
                            ActionCard("Inteligência artificial", "Escolher provedor e configurar a IA", Icons.Default.Psychology, panel) { context.startActivity(Intent(context, AiSettingsActivity::class.java)) }
                            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(22.dp)) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("ÁUDIO E MICROFONE", color = accent, fontWeight = FontWeight.Bold)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("Cancelador de ruído", color = Color.White, fontWeight = FontWeight.SemiBold)
                                            Text(noiseCancellationStatus, color = muted, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Switch(checked = noiseCancellationEnabled, onCheckedChange = onNoiseCancellationChanged)
                                    }
                                    Text("Usa o filtro de voz do Android quando o aparelho e o serviço de reconhecimento permitem.", color = muted, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(22.dp)) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("CONTROLE POR VOZ", color = accent, fontWeight = FontWeight.Bold)
                                    Text(if (wakeWordEnabled) "Palavra-chave ativada. Diga Jarvis." else "Ative para chamar o assistente por voz.", color = muted)
                                    Text(listeningStatus, color = Color.White, style = MaterialTheme.typography.bodySmall)
                                    Button(onClick = onListen, modifier = Modifier.fillMaxWidth()) { Text(if (wakeWordEnabled) "Desativar voz" else "Ativar palavra-chave") }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun HeroCard(panel: Color, accent: Color, title: String, label: String) {
    Card(modifier = Modifier.fillMaxWidth().height(250.dp), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = panel)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF51456B), panel))), contentAlignment = Alignment.BottomStart) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Album, null, tint = accent, modifier = Modifier.size(54.dp))
                Text(label, color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, muted: Color) {
    Text(text, color = muted, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun ActionCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, panel: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(panel).clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color(0xFFBDA7FF), modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, color = Color(0xFFB8B7C5), style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Color(0xFFB8B7C5))
    }
}

@Composable
private fun ActionTile(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, panel: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier = modifier.clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = Color(0xFFBDA7FF))
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, panel: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Color(0xFFB8B7C5), style = MaterialTheme.typography.labelSmall)
            Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}
