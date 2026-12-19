package com.damdarangha.moghayerat.ui.screen.warehouse

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.room.withTransaction
import com.damdarangha.moghayerat.MoghayeratApplication
import com.damdarangha.moghayerat.data.db.entity.WarehouseEntity
import com.damdarangha.moghayerat.data.db.entity.WorkflowEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseScreen(onBack: () -> Unit) {
    val app = MoghayeratApplication.instance
    val warehouses by remember { app.database.warehouseDao().observeAll() }.collectAsState(initial = emptyList())
    val workflows by remember { app.database.workflowDao().observeAllWorkflows() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var mode by remember { mutableStateOf<String?>(null) }
    var target by remember { mutableStateOf<WarehouseEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    fun open(value: String, warehouse: WarehouseEntity? = null) {
        mode = value; target = warehouse; name = if (value == "rename") warehouse?.name.orEmpty() else ""
    }
    Scaffold(topBar = { TopAppBar(title = { Text("مدیریت انبارها") }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
    }) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("هر انبار گردش‌کارها و موجودی مستقل دارد. داده‌های قبلی در انبار اصلی باقی می‌مانند.", style = MaterialTheme.typography.bodyMedium)
                Button({ open("add") }, Modifier.fillMaxWidth()) { Text("افزودن انبار") }
            }
            items(warehouses, key = { it.id }) { warehouse ->
                val list = workflows.filter { it.warehouseId == warehouse.id }
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(warehouse.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("گردش کار: ${list.size}")
                        list.forEach { Text("• " + it.name, style = MaterialTheme.typography.bodySmall) }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton({ open("rename", warehouse) }, Modifier.weight(1f)) { Text("تغییر نام") }
                            Button({ open("workflow", warehouse) }, Modifier.weight(1f)) { Text("گردش کار جدید") }
                        }
                    }
                }
            }
        }
    }
    mode?.let { action ->
        AlertDialog(onDismissRequest = { if(!saving) mode = null },
            title = { Text(when(action) { "add" -> "انبار جدید"; "rename" -> "تغییر نام انبار"; else -> "گردش کار در " + target?.name.orEmpty() }) },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("نام") }, enabled = !saving) },
            confirmButton = { Button(onClick = {
                val value = name.trim()
                val warehouse = target
                saving = true
                scope.launch {
                    try {
                        app.database.withTransaction {
                            require(value.isNotEmpty() && value.length <= 100) { "نام نامعتبر است" }
                            when(action) {
                                "add" -> app.database.warehouseDao().insert(WarehouseEntity(name = value))
                                "rename" -> app.database.warehouseDao().rename(checkNotNull(warehouse).id, value)
                                else -> {
                                    val id = checkNotNull(warehouse).id
                                    check(app.database.warehouseDao().getById(id) != null)
                                    val inserted = app.database.workflowDao().insert(WorkflowEntity(name = value, displayOrder = 0,
                                        isActive = true, createdAt = System.currentTimeMillis(), warehouseId = id))
                                    check(inserted != -1L) { "نام گردش کار تکراری است" }
                                }
                            }
                        }
                        mode = null
                        snackbar.showSnackbar("ذخیره شد")
                    } catch(e: CancellationException) { throw e }
                    catch(e: Exception) { snackbar.showSnackbar("خطا: " + e.message) }
                    finally { saving = false }
                }
            }, enabled = name.isNotBlank() && !saving) { Text("ذخیره") } },
            dismissButton = { TextButton({ mode = null }, enabled = !saving) { Text("انصراف") } })
    }
}
