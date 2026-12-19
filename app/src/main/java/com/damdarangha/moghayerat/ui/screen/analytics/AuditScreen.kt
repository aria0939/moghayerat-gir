package com.damdarangha.moghayerat.ui.screen.analytics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.damdarangha.moghayerat.MoghayeratApplication
import com.damdarangha.moghayerat.data.db.entity.StatHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditScreen(onBack: () -> Unit) {
    val app = MoghayeratApplication.instance
    var rows by remember { mutableStateOf(emptyList<StatHistoryEntity>()) }
    var products by remember { mutableStateOf(emptyMap<Long,String>()) }
    var limit by remember { mutableStateOf(100) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<StatHistoryEntity?>(null) }
    LaunchedEffect(limit) {
        loading = true
        try {
            val result = withContext(Dispatchers.IO) {
                app.database.statHistoryDao().getRecent(limit,0) to app.database.productDao().getAllProducts().associate { it.id to it.name }
            }
            rows = result.first; products = result.second
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { error = e.message }
        finally { loading = false }
    }
    Scaffold(topBar = { TopAppBar(title = { Text("تاریخچه تغییرات") }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
    }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            if(!loading && rows.isEmpty()) item { Text("هنوز سابقه‌ای ثبت نشده است.") }
            items(rows, key = { it.id }) { entry ->
                OutlinedCard(onClick = { selected = entry }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(products[entry.productId] ?: "محصول #${entry.productId}", fontWeight = FontWeight.Bold)
                        Text(entry.isoDate + " • " + entry.changeType)
                        Text(SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(entry.changedAt)), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if(rows.size >= limit) item { OutlinedButton({ limit += 100 }, Modifier.fillMaxWidth()) { Text("موارد بیشتر") } }
        }
    }
    selected?.let { item ->
        AlertDialog(onDismissRequest = { selected = null }, title = { Text("جزئیات تغییر") },
            text = { SelectionContainer { Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
                Text(item.note); Text("قبل", fontWeight = FontWeight.Bold); Text(item.previousValue ?: "—")
                Text("بعد", fontWeight = FontWeight.Bold); Text(item.newValue ?: "—")
            } } }, confirmButton = { TextButton({ selected = null }) { Text("بستن") } })
    }
}
