package com.damdarangha.moghayerat.ui.screen.productmanagement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.damdarangha.moghayerat.MoghayeratApplication
import com.damdarangha.moghayerat.domain.model.PackagingType
import com.damdarangha.moghayerat.domain.model.Product
import com.damdarangha.moghayerat.domain.model.ProductGroup

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductManagementScreen(
    onBack: () -> Unit,
    viewModel: ProductManagementViewModel = viewModel(
        factory = ProductManagementViewModel.factory(MoghayeratApplication.instance)
    )
) {
    val state by viewModel.uiState.collectAsState()
    val app = MoghayeratApplication.instance
    val workflows by remember { app.workflowRepository.observeAllWorkflows() }.collectAsState(initial = emptyList())
    val warehouses by remember { app.database.warehouseDao().observeAll() }.collectAsState(initial = emptyList())
    val workflowNames = workflows.associate { w -> w.id to ((warehouses.firstOrNull { it.id == w.warehouseId }?.name ?: "—") + " / " + w.name) }
    var selectedWorkflow by remember { mutableStateOf<Long?>(null) }
    var filterExpanded by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteDialog by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("مدیریت محصولات") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                windowInsets = WindowInsets.statusBars
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.showAddDialog() },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("افزودن محصول") }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { filterExpanded = true }) { Text(workflowNames[selectedWorkflow] ?: "همه انبارها و گردش کارها") }
                androidx.compose.material3.DropdownMenu(filterExpanded, { filterExpanded = false }) {
                    androidx.compose.material3.DropdownMenuItem(text = { Text("همه") }, onClick = { selectedWorkflow = null; filterExpanded = false })
                    workflows.forEach { w ->
                        androidx.compose.material3.DropdownMenuItem(text = { Text(workflowNames[w.id] ?: w.name) }, onClick = { selectedWorkflow = w.id; filterExpanded = false })
                    }
                }
            }
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("جست‌وجوی محصول...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true
            )
            Spacer(modifier = Modifier.padding(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.products.filter { selectedWorkflow == null || it.workflowId == selectedWorkflow }, key = { it.id }) { product ->
                    ProductItemCard(
                        product = product,
                        scopeName = workflowNames[product.workflowId] ?: "—",
                        onEdit = { viewModel.showEditDialog(product) },
                        onToggleActive = { viewModel.toggleActive(product) },
                        onDelete = { showDeleteDialog = product }
                    )
                }
            }
        }
    }

    // دیالوگ افزودن/ویرایش
    if (state.showAddDialog) {
        ProductFormDialog(
            product = state.editingProduct,
            workflows = workflows.filter { it.isActive }.map { it.id to (workflowNames[it.id] ?: it.name) },
            preferredWorkflow = selectedWorkflow,
            onDismiss = { viewModel.hideDialog() },
            onConfirm = { name, group, packagingType, boxCapacity, displayOrder, workflowId ->
                viewModel.addOrUpdateProduct(name, group, packagingType, boxCapacity, displayOrder, workflowId)
            }
        )
    }

    // دیالوگ تأیید حذف
    showDeleteDialog?.let { product ->
        AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("حذف محصول") },
            text = {
                Text(
                    if (product.isActive)
                        "آیا از حذف «${product.name}» مطمئن هستید؟ اگر این محصول آمار ثبت‌شده داشته باشد، غیرفعال می‌شود."
                    else "آیا از حذف «${product.name}» مطمئن هستید؟"
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteProduct(product)
                    showDeleteDialog = null
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun ProductItemCard(
    product: Product,
    scopeName: String,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (product.isActive)
                MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(1.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (product.isActive)
                            MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(scopeName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.padding(2.dp))
                    Row {
                        SuggestionChip(onClick = {}, label = { Text(product.group.displayName) })
                        Spacer(modifier = Modifier.width(4.dp))
                        SuggestionChip(
                            onClick = {},
                            label = {
                                Text(if (product.isRoundBox) "باکس رند"
                                else "باکس ${product.boxCapacity.toPersian()}")
                            }
                        )
                        if (!product.isActive) {
                            Spacer(modifier = Modifier.width(4.dp))
                            SuggestionChip(onClick = {}, label = { Text("غیرفعال") })
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "ویرایش")
                    }
                    IconButton(onClick = onToggleActive) {
                        Icon(
                            imageVector = if (product.isActive) Icons.Default.Block
                            else Icons.Default.Check,
                            contentDescription = if (product.isActive) "غیرفعال کردن"
                            else "فعال کردن"
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProductFormDialog(
    product: Product?,
    workflows: List<Pair<Long,String>>,
    preferredWorkflow: Long?,
    onDismiss: () -> Unit,
    onConfirm: (String, ProductGroup, PackagingType, Int, Int, Long) -> Unit
) {
    var name by remember(product) { mutableStateOf(product?.name ?: "") }
    var workflowId by remember(product, preferredWorkflow) { mutableStateOf(product?.workflowId ?: preferredWorkflow ?: 0L) }
    var workflowExpanded by remember { mutableStateOf(false) }
    var selectedGroup by remember(product) {
        mutableStateOf(product?.group ?: ProductGroup.STERILE)
    }
    var selectedPackaging by remember(product) {
        mutableStateOf(product?.packagingType ?: PackagingType.STERILE)
    }
    var boxCapacity by remember(product) {
        mutableStateOf(product?.boxCapacity?.toString() ?: "10")
    }
    var displayOrder by remember(product) {
        mutableStateOf(product?.displayOrder?.toString() ?: "1")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (product == null) "افزودن محصول جدید" else "ویرایش محصول",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (product == null) {
                    Text("انبار و گردش کار", style = MaterialTheme.typography.labelMedium)
                    TextButton(onClick = { workflowExpanded = true }) {
                        Text(workflows.firstOrNull { it.first == workflowId }?.second ?: "انتخاب گردش کار الزامی است")
                    }
                    androidx.compose.material3.DropdownMenu(workflowExpanded, { workflowExpanded = false }) {
                        workflows.forEach { (id, label) ->
                            androidx.compose.material3.DropdownMenuItem(text = { Text(label) }, onClick = { workflowId = id; workflowExpanded = false })
                        }
                    }
                }
                // فیلد نام محصول
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام محصول") },
                    placeholder = { Text("مثلاً: شیر کم چرب ۹۰۰cc") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // بخش گروه محصول
                Text(
                    text = "گروه محصول",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProductGroup.entries.forEach { group ->
                        FilterChip(
                            selected = selectedGroup == group,
                            onClick = {
                                selectedGroup = group
                                // تنظیم خودکار نوع بسته‌بندی و ظرفیت
                                when (group) {
                                    ProductGroup.STERILE -> {
                                        selectedPackaging = PackagingType.STERILE
                                        if (boxCapacity.toIntOrNull() == null ||
                                            boxCapacity.toInt() !in 1..1000) {
                                            boxCapacity = "10"
                                        }
                                    }
                                    ProductGroup.MILK -> {
                                        selectedPackaging = PackagingType.STANDARD_BOX
                                        if (boxCapacity.toIntOrNull() == null ||
                                            boxCapacity.toInt() !in 1..1000) {
                                            boxCapacity = "6"
                                        }
                                    }
                                    ProductGroup.YOGHURT_BOX -> {
                                        selectedPackaging = PackagingType.TUB
                                        boxCapacity = "4"
                                    }
                                    ProductGroup.DATE -> {
                                        selectedPackaging = PackagingType.ROUND_BOX
                                        boxCapacity = "1"
                                    }
                                    ProductGroup.DONUT_CAKE -> {
                                        selectedPackaging = PackagingType.STANDARD_BOX
                                        if (boxCapacity.toIntOrNull() == null ||
                                            boxCapacity.toInt() !in 1..1000) {
                                            boxCapacity = "20"
                                        }
                                    }
                                }
                            },
                            label = { Text(group.displayName) }
                        )
                    }
                }

                // بخش نوع بسته‌بندی
                Text(
                    text = "نوع بسته‌بندی",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PackagingType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedPackaging == type,
                            onClick = { selectedPackaging = type },
                            label = { Text(type.displayName) }
                        )
                    }
                }

                // فیلد ظرفیت باکس
                OutlinedTextField(
                    value = boxCapacity,
                    onValueChange = { boxCapacity = it.filter { c -> c.isDigit() } },
                    label = { Text("ظرفیت باکس (تعداد واحد در هر باکس)") },
                    supportingText = {
                        if (selectedPackaging == PackagingType.ROUND_BOX) {
                            Text("برای باکس رند، این مقدار نادیده گرفته می‌شود")
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = selectedPackaging != PackagingType.ROUND_BOX,
                    modifier = Modifier.fillMaxWidth()
                )

                // فیلد ترتیب نمایش
                OutlinedTextField(
                    value = displayOrder,
                    onValueChange = { displayOrder = it.filter { c -> c.isDigit() } },
                    label = { Text("ترتیب نمایش") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && (product != null || workflows.any { it.first == workflowId })) {
                        onConfirm(
                            name.trim(),
                            selectedGroup,
                            selectedPackaging,
                            boxCapacity.toIntOrNull() ?: 1,
                            displayOrder.toIntOrNull() ?: 0,
                            workflowId
                        )
                    }
                }, enabled = name.isNotBlank() && (product != null || workflows.any { it.first == workflowId })
            ) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

private fun Int.toPersian(): String {
    val persianDigits = arrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return this.toString().map { c ->
        if (c.isDigit()) persianDigits[c - '0'] else c
    }.joinToString("")
}
