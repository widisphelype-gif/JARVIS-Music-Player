package com.jarvis.music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

class AiSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initial = AiAssistantApi.loadConfig(this)
        setContent {
            var provider by remember { mutableStateOf(initial.provider) }
            var openAiKey by remember { mutableStateOf(initial.openAiKey) }
            var geminiKey by remember { mutableStateOf(initial.geminiKey) }
            var claudeKey by remember { mutableStateOf(initial.claudeKey) }
            var openAiModel by remember { mutableStateOf(initial.openAiModel) }
            var geminiModel by remember { mutableStateOf(initial.geminiModel) }
            var claudeModel by remember { mutableStateOf(initial.claudeModel) }
            var status by remember { mutableStateOf("As chaves ficam salvas no armazenamento criptografado do aparelho.") }
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFB9A2FF), background = Color(0xFF101114), surface = Color(0xFF1C1D21))) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("CÉREBRO DO JARVIS", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text("Escolha qual IA vai responder quando você conversar com o JARVIS.", color = Color.LightGray)
                    AiProvider.values().forEach { option ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                            RadioButton(selected = provider == option, onClick = { provider = option })
                            Text(option.label, modifier = Modifier.padding(top = 12.dp), color = Color.White)
                        }
                    }
                    HorizontalDivider()
                    Text("OPENAI", color = Color(0xFFB9A2FF))
                    OutlinedTextField(openAiKey, { openAiKey = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Chave da API OpenAI") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                    OutlinedTextField(openAiModel, { openAiModel = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Modelo OpenAI") }, singleLine = true)
                    Text("GOOGLE GEMINI", color = Color(0xFFB9A2FF))
                    OutlinedTextField(geminiKey, { geminiKey = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Chave da API Gemini") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                    OutlinedTextField(geminiModel, { geminiModel = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Modelo Gemini") }, singleLine = true)
                    Text("ANTHROPIC CLAUDE", color = Color(0xFFB9A2FF))
                    OutlinedTextField(claudeKey, { claudeKey = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Chave da API Claude") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                    OutlinedTextField(claudeModel, { claudeModel = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Modelo Claude") }, singleLine = true)
                    Text("Cada provedor exige sua própria chave. O uso pode gerar cobrança na conta do provedor. Peça ajuda a um responsável antes de ativar cobrança.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                    Text("Aviso: as chaves são criptografadas no aparelho, mas chamadas diretas do app não oferecem a mesma proteção de um servidor privado.", color = Color(0xFFFFCC80), style = MaterialTheme.typography.bodySmall)
                    Text(status, color = Color(0xFFB9A2FF))
                    Button(
                        onClick = {
                            AiAssistantApi.saveConfig(this@AiSettingsActivity, AiConfig(provider, openAiKey, geminiKey, claudeKey, openAiModel, geminiModel, claudeModel))
                            status = "Configurações salvas. IA selecionada: ${provider.label}."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Salvar configurações") }
                    OutlinedButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Voltar") }
                }
            }
        }
    }
}
