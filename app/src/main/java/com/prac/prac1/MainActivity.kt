package com.prac.prac1

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val viewModel = DiaryViewModel(this)
        setContent {
            DiaryApp(viewModel)
        }
    }
}

data class DiaryEntry(
    val filename: String,
    val title: String,
    val text: String,
    val timestamp: Long,
    val preview: String
)

class DiaryViewModel(private val context: Context) : ViewModel() {
    private val _entries = MutableStateFlow<List<DiaryEntry>>(emptyList())
    val entries: StateFlow<List<DiaryEntry>> = _entries

    private val _currentEntry = MutableStateFlow<DiaryEntry?>(null)
    val currentEntry: StateFlow<DiaryEntry?> = _currentEntry

    private val _isEditing = MutableStateFlow(false)
    val isEditing: StateFlow<Boolean> = _isEditing

    init {
        loadAllEntries()
    }

    private fun loadAllEntries() {
        viewModelScope.launch(Dispatchers.IO) {
            val files = context.filesDir.listFiles() ?: emptyArray()
            val entries = files
                .filter { it.isFile && it.name.endsWith(".txt") }
                .map { parseEntry(it) }
                .sortedByDescending { it.timestamp }

            _entries.value = entries
        }
    }

    private fun parseEntry(file: File): DiaryEntry {
        val content = file.readText()
        val lines = content.split("\n", limit = 2)
        val title = if (lines.size > 1 && lines[0].isNotEmpty()) lines[0] else "Без названия"
        val text = if (lines.size > 1) lines[1] else lines[0]
        val preview = text.take(40).replace("\n", " ")
        val timestamp = file.lastModified()

        return DiaryEntry(
            filename = file.name,
            title = title,
            text = content,
            timestamp = timestamp,
            preview = preview
        )
    }

    fun createNewEntry() {
        _currentEntry.value = null
        _isEditing.value = true
    }

    fun editEntry(entry: DiaryEntry) {
        _currentEntry.value = entry
        _isEditing.value = true
    }

    fun saveEntry(title: String, text: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val contentToSave = if (title.isNotEmpty()) "$title\n$text" else text
            val filename = if (_currentEntry.value == null) {
                "${System.currentTimeMillis()}_${title.take(20).replace(" ", "_")}.txt"
            } else {
                _currentEntry.value?.filename ?: "${System.currentTimeMillis()}.txt"
            }

            val file = File(context.filesDir, filename)
            file.writeText(contentToSave)

            if (_currentEntry.value == null) {
                val newEntry = parseEntry(file)
                _entries.value = listOf(newEntry) + _entries.value
            } else {
                val updatedEntry = parseEntry(file)
                _entries.value = _entries.value.map {
                    if (it.filename == updatedEntry.filename) updatedEntry else it
                }
            }

            _isEditing.value = false
            _currentEntry.value = null
        }
    }

    fun deleteEntry(filename: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = File(context.filesDir, filename)
            file.delete()
            _entries.value = _entries.value.filter { it.filename != filename }
        }
    }

    fun closeEditor() {
        _isEditing.value = false
        _currentEntry.value = null
    }
}

@Composable
fun DiaryApp(viewModel: DiaryViewModel) {
    val lightColorScheme = lightColorScheme(
        primary = Color(0xFF006687),
        background = Color.White,
        surface = Color.White
    )

    MaterialTheme(colorScheme = lightColorScheme) {
        DiaryContent(viewModel)
    }
}

@Composable
fun DiaryContent(viewModel: DiaryViewModel) {
    val isEditing by viewModel.isEditing.collectAsState()
    val entries by viewModel.entries.collectAsState()

    if (isEditing) {
        EditorScreen(viewModel)
    } else {
        ListScreen(viewModel, entries)
    }
}

@Composable
fun ListScreen(viewModel: DiaryViewModel, entries: List<DiaryEntry>) {
    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.createNewEntry() },
                containerColor = Color(0xFF006687),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(padding)
        ) {
            Text(
                text = "Мой дневник",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                modifier = Modifier.padding(16.dp)
            )

            if (entries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "У вас пока нет записей",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    Text(
                        text = "Нажмите +, чтобы создать первую",
                        fontSize = 14.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries) { entry ->
                        EntryCard(entry, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
fun EntryCard(entry: DiaryEntry, viewModel: DiaryViewModel) {
    var showDeleteMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { viewModel.editEntry(entry) },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = entry.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.preview,
                    fontSize = 12.sp,
                    color = Color.Gray,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    text = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(entry.timestamp)),
                    fontSize = 11.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { showDeleteMenu = !showDeleteMenu },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFE53935))
                }

                if (showDeleteMenu) {
                    Button(
                        onClick = {
                            viewModel.deleteEntry(entry.filename)
                            showDeleteMenu = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Text("Удалить", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun EditorScreen(viewModel: DiaryViewModel) {
    val currentEntry by viewModel.currentEntry.collectAsState()

    var title by remember { mutableStateOf(currentEntry?.title ?: "") }
    var text by remember { mutableStateOf(currentEntry?.let {
        val lines = it.text.split("\n", limit = 2)
        if (lines.size > 1 && title.isEmpty()) lines[1] else it.text
    } ?: "") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.closeEditor() }) {
                Icon(Icons.Default.ArrowBack, contentDescription = null, tint = Color(0xFF006687))
            }
            Text(
                text = if (currentEntry == null) "Новая запись" else "Редактировать",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                modifier = Modifier.weight(1f)
            )
        }

        TextField(
            value = title,
            onValueChange = { title = it },
            placeholder = { Text("Заголовок (опционально)", color = Color.Gray) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = Color(0xFFF5F5F5),
                focusedContainerColor = Color(0xFFF5F5F5),
                unfocusedIndicatorColor = Color.Transparent,
                focusedIndicatorColor = Color(0xFF006687)
            )
        )

        TextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("Ваша запись...", color = Color.Gray) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 8.dp),
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = Color(0xFFF5F5F5),
                focusedContainerColor = Color(0xFFF5F5F5),
                unfocusedIndicatorColor = Color.Transparent,
                focusedIndicatorColor = Color(0xFF006687)
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { viewModel.closeEditor() },
                modifier = Modifier
                    .weight(1f)
                    .padding(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Отмена", color = Color.White)
            }

            Button(
                onClick = { viewModel.saveEntry(title, text) },
                modifier = Modifier
                    .weight(1f)
                    .padding(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF006687)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Сохранить", color = Color.White)
            }
        }
    }
}
