package com.local.meetingassistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.local.meetingassistant.util.PdfGenerator
import com.local.meetingassistant.util.SettingsStore
import com.local.meetingassistant.util.SpeechTranscriber
import com.local.meetingassistant.util.Summarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var settings: SettingsStore
    private var transcriber: SpeechTranscriber? = null

    private val requestMicPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) Toast.makeText(this, "Microphone permission is required to record", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsStore(this)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestMicPermission.launch(Manifest.permission.RECORD_AUDIO)
        }

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppScreen()
                }
            }
        }
    }

    @Composable
    fun AppScreen() {
        var isRecording by remember { mutableStateOf(false) }
        var isProcessing by remember { mutableStateOf(false) }
        var liveTranscript by remember { mutableStateOf("") }
        var showSettings by remember { mutableStateOf(false) }
        var statusMessage by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()

        if (showSettings) {
            SettingsScreen(settings, onDone = { showSettings = false })
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sydex Speech", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showSettings = true }) { Text("Settings") }
            }

            Spacer(Modifier.height(40.dp))

            Text(
                when {
                    isRecording -> "🔴 Recording…"
                    isProcessing -> "⏳ Generating document…"
                    else -> "🎙️ Ready"
                },
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    if (!isRecording) {
                        if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO)
                            != PackageManager.PERMISSION_GRANTED
                        ) {
                            requestMicPermission.launch(Manifest.permission.RECORD_AUDIO)
                            return@Button
                        }
                        liveTranscript = ""
                        transcriber = SpeechTranscriber(this@MainActivity) { updated ->
                            liveTranscript = updated
                        }
                        transcriber?.start()
                        isRecording = true
                        statusMessage = ""
                    } else {
                        val finalTranscript = transcriber?.stop().orEmpty()
                        isRecording = false
                        isProcessing = true

                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                Summarizer.summarize(finalTranscript, settings.provider, settings.apiKey)
                            }
                            val file = withContext(Dispatchers.IO) {
                                PdfGenerator.create(this@MainActivity, finalTranscript, result.text)
                            }
                            isProcessing = false
                            statusMessage = if (result.isAi) "AI summary generated ✅" else
                                "Basic summary generated (add an API key in Settings for smarter AI summaries) ✅"

                            val uri = FileProvider.getUriForFile(
                                this@MainActivity, "com.local.meetingassistant.fileprovider", file
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/pdf")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            try {
                                startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(this@MainActivity, "Saved to Documents folder", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                enabled = !isProcessing
            ) {
                Text(if (isRecording) "Stop && Generate Document" else "Start Recording")
            }

            Spacer(Modifier.height(24.dp))

            if (statusMessage.isNotBlank()) {
                Text(statusMessage, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(16.dp))
            }

            if (liveTranscript.isNotBlank()) {
                Text("Live transcript:", fontWeight = FontWeight.Bold)
                Text(
                    liveTranscript,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp)
                )
            }
        }
    }

    @Composable
    fun SettingsScreen(settings: SettingsStore, onDone: () -> Unit) {
        var provider by remember { mutableStateOf(settings.provider) }
        var apiKey by remember { mutableStateOf(settings.apiKey) }

        Column(modifier = Modifier.padding(24.dp)) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(24.dp))

            Text("AI provider for smarter summaries (optional):")
            Spacer(Modifier.height(8.dp))
            Row {
                listOf("none", "openai", "anthropic").forEach { option ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 16.dp)) {
                        RadioButton(selected = provider == option, onClick = { provider = option })
                        Text(option)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API key (leave blank if provider is 'none')") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions.Default
            )

            Spacer(Modifier.height(8.dp))
            Text(
                "Without a key, summaries use a built-in on-device summarizer — nothing leaves your phone. " +
                    "With a key, only the text transcript is sent to the provider to generate the summary.",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(Modifier.height(24.dp))
            Row {
                Button(onClick = {
                    settings.provider = provider
                    settings.apiKey = apiKey
                    onDone()
                }) { Text("Save") }
                Spacer(Modifier.width(12.dp))
                TextButton(onClick = onDone) { Text("Cancel") }
            }
        }
    }
}
