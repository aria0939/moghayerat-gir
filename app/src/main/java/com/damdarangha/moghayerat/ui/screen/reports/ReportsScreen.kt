package com.damdarangha.moghayerat.ui.screen.reports

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.damdarangha.moghayerat.MoghayeratApplication
import com.damdarangha.moghayerat.data.db.entity.DailyStatEntity
import com.damdarangha.moghayerat.ui.components.StatusChip
import com.damdarangha.moghayerat.domain.model.StatusType
import com.damdarangha.moghayerat.util.JalaliDateConverter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    onBack: () -> Unit,
    onAnalyticsClick: () -> Unit = {},
    viewModel: ReportsViewModel = viewModel(
        factory = ReportsViewModel.factory(MoghayeratApplication.instance)
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val warehouses by remember { MoghayeratApplication.instance.database.warehouseDao().observeAll() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showPdfDialog by remember { mutableStateOf(false) }
    var showMissingWarning by remember { mutableStateOf(false) }

    // به‌روزرسانی گزارش وقتی کاربر از صفحه ثبت آمار برمی‌گردد
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshReport()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Launcher برای ذخیره فایل (ACTION_CREATE_DOCUMENT)
    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.savePdfToDestination(uri) { success, message ->
                viewModel.showError(message)
            }
        } else {
            viewModel.showError("ذخیره فایل لغو شد")
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("گزارش‌ها") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                }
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
            OutlinedButton(onClick = onAnalyticsClick, modifier = Modifier.fillMaxWidth()) {
                Text("گزارش هفتگی / ماهانه و Excel")
            }
            // انتخاب گردش کار
            if (state.workflows.isNotEmpty()) {
                Text(
                    text = "انتخاب گردش کار:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.workflows.forEach { workflow ->
                        FilterChip(
                            selected = state.selectedWorkflow?.id == workflow.id,
                            onClick = { viewModel.selectWorkflow(workflow) },
                            label = { Text((warehouses.firstOrNull { it.id == workflow.warehouseId }?.name ?: "—") + " / " + workflow.name) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // کارت آمار
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "گزارش روزانه - ${state.jalaliDate}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SummaryItem("کل محصولات", state.products.size)
                        SummaryItem("ثبت‌شده", state.stats.size)
                        SummaryItem("مغایرت صفر", state.zeroVarianceCount)
                        SummaryItem("کسری", state.deficitCount)
                        SummaryItem("اضافه", state.surplusCount)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // دکمه خروجی PDF آمارگیری
            Button(
                onClick = {
                    val missing = state.products.size - state.stats.size
                    if (missing > 0) {
                        showMissingWarning = true
                    } else {
                        showPdfDialog = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                Spacer(modifier = Modifier.padding(end = 6.dp))
                Text("خروجی PDF آمارگیری")
            }

            // دکمه‌های باز کردن، ذخیره و اشتراک‌گذاری (فقط وقتی فایل ساخته شده)
            if (state.reportFile != null) {
                Spacer(modifier = Modifier.height(8.dp))

                // نمایش محل فایل
                Text(
                    text = "فایل ساخته شد: ${state.reportFile?.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                // دکمه باز کردن PDF
                OutlinedButton(
                    onClick = {
                        try {
                            ReportExporter.openPdf(context, state.reportFile!!)
                        } catch (e: ActivityNotFoundException) {
                            viewModel.showError("برنامه‌ای برای باز کردن فایل PDF یافت نشد. لطفاً یک PDF Viewer نصب کنید.")
                        } catch (e: Exception) {
                            viewModel.showError("خطا در باز کردن PDF: ${e.message}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PlayCircle, contentDescription = null)
                    Spacer(modifier = Modifier.padding(end = 6.dp))
                    Text("باز کردن PDF")
                }

                Spacer(modifier = Modifier.height(6.dp))

                // دکمه ذخیره در گوشی
                OutlinedButton(
                    onClick = {
                        val fileName = state.reportFile?.name ?: "report.pdf"
                        saveFileLauncher.launch(fileName)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.padding(end = 6.dp))
                    Text("ذخیره PDF در گوشی")
                }

                Spacer(modifier = Modifier.height(6.dp))

                // دکمه اشتراک‌گذاری
                OutlinedButton(
                    onClick = {
                        try {
                            ReportExporter.shareFile(context, state.reportFile!!)
                        } catch (e: ActivityNotFoundException) {
                            viewModel.showError("برنامه‌ای برای اشتراک‌گذاری یافت نشد.")
                        } catch (e: Exception) {
                            viewModel.showError("خطا در اشتراک‌گذاری: ${e.message}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.padding(end = 6.dp))
                    Text("اشتراک‌گذاری PDF")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // فهرست آمار یا پیام خالی
            if (state.stats.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (state.selectedWorkflow != null && state.products.isNotEmpty())
                            "هنوز آماری برای امروز ثبت نشده است"
                        else "هنوز گردش کاری انتخاب نشده است",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "با ثبت آمار محصولات، گزارش در اینجا نمایش داده می‌شود",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                // بهینه‌سازی: Map برای دسترسی O(1) به‌جای linear search
                val productsById = remember(state.products) {
                    state.products.associateBy { it.id }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.stats, key = { it.id }) { stat ->
                        val productName = productsById[stat.productId]?.name ?: "نامشخص"
                        ReportItemCard(stat, productName)
                    }
                }
            }
        }
    }

    // دیالوگ انتخاب نوع گزارش PDF
    if (showPdfDialog) {
        var selectedReportType by remember { mutableStateOf(ReportType.FULL) }
        AlertDialog(
            onDismissRequest = { showPdfDialog = false },
            title = { Text("نوع گزارش PDF") },
            text = {
                Column {
                    ReportType.entries.forEach { type ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = selectedReportType == type,
                                onClick = { selectedReportType = type }
                            )
                            Text(
                                text = type.label,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPdfDialog = false
                        viewModel.exportToPdf(selectedReportType)
                    }
                ) { Text("ساخت PDF") }
            },
            dismissButton = {
                TextButton(onClick = { showPdfDialog = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    // هشدار محصولات ثبت‌نشده
    if (showMissingWarning) {
        val missing = state.products.size - state.stats.size
        AlertDialog(
            onDismissRequest = { showMissingWarning = false },
            title = { Text("هشدار: محصولات ثبت‌نشده") },
            text = {
                Text(
                    "$missing محصول هنوز ثبت نشده است.\n\n" +
                    "می‌توانید گزارش موقت تهیه کنید یا به تکمیل محصولات برگردید."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMissingWarning = false
                        showPdfDialog = true
                    }
                ) { Text("گزارش موقت") }
            },
            dismissButton = {
                TextButton(onClick = { showMissingWarning = false }) {
                    Text("بازگشت")
                }
            }
        )
    }
}

@Composable
private fun SummaryItem(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toPersian(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun ReportItemCard(stat: DailyStatEntity, productName: String) {
    val statusType = when {
        stat.closingVariance == 0 -> StatusType.ZERO
        stat.closingVariance > 0 -> StatusType.DEFICIT
        else -> StatusType.SURPLUS
    }
    val varianceText = when {
        stat.closingVariance == 0 -> "صفر"
        stat.closingVariance > 0 -> "کسری ${stat.closingVariance.toPersian()}"
        else -> "اضافه ${(-stat.closingVariance).toPersian()}"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(1.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = productName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                StatusChip(statusType = statusType, label = varianceText)
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ReportValueItem("مانده شب گذشته", stat.openingStockTotal)
                ReportValueItem("بارگیری صبح", stat.morningLoadingTotal)
                ReportValueItem("رسید", stat.receiptTotal)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ReportValueItem("برگشت به انبار", stat.returnsTotal)
                ReportValueItem("میان روز", stat.midDayLoadingTotal)
                ReportValueItem("بارگیری شب", stat.nightLoadingTotal)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ReportValueItem("هدایا", stat.giftsTotal)
                ReportValueItem("ضایعات", stat.wasteTotal)
                ReportValueItem("مورد انتظار", stat.expectedClosingStockTotal)
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ReportValueItem("واقعی", stat.currentStockTotal ?: 0)
                ReportValueItem("مغایرت", stat.closingVariance)
            }
        }
    }
}

@Composable
private fun ReportValueItem(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value.toPersian(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun Int.toPersian(): String {
    val persianDigits = arrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return this.toString().map { c ->
        if (c.isDigit()) persianDigits[c - '0'] else c
    }.joinToString("")
}
