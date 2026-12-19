package com.damdarangha.moghayerat.ui.screen.analytics

import android.app.DatePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.withTransaction
import com.damdarangha.moghayerat.MoghayeratApplication
import com.damdarangha.moghayerat.ui.screen.reports.ReportExporter
import com.damdarangha.moghayerat.util.JalaliDateConverter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class AnalyticsState(val scopes: List<Pair<Long,String>> = emptyList(), val scopeId: Long? = null,
    val days: Int = 7, val end: LocalDate = LocalDate.now(), val report: PeriodReport? = null,
    val loading: Boolean = true, val exporting: Boolean = false, val error: String? = null)

class AnalyticsViewModel(private val app: MoghayeratApplication): ViewModel() {
    private val _state = MutableStateFlow(AnalyticsState())
    val state = _state.asStateFlow()
    private var loadJob: Job? = null
    init { refresh() }
    fun select(id: Long?) { _state.update { it.copy(scopeId = id) }; refresh() }
    fun days(value: Int) { _state.update { it.copy(days = value) }; refresh() }
    fun end(value: LocalDate) { _state.update { it.copy(end = value) }; refresh() }
    fun clearError() { _state.update { it.copy(error = null) } }
    fun refresh() {
        loadJob?.cancel()
        val query = _state.value
        _state.update { it.copy(loading = true, report = null, error = null) }
        loadJob = viewModelScope.launch {
            try {
                val range = PeriodRange.rolling(query.end, query.days)
                val (scopes, report) = withContext(Dispatchers.IO) {
                    app.database.withTransaction {
                        val workflows = app.database.workflowDao().getAll().associateBy { it.id }
                        val warehouses = app.database.warehouseDao().getAll()
                        val names = warehouses.associate { it.id to it.name }
                        val products = app.database.productDao().getAllProducts().associateBy { it.id }
                        val rows = app.database.dailyStatDao().getRange(range.start.toString(), range.end.toString()).mapNotNull { stat ->
                            val product = products[stat.productId] ?: return@mapNotNull null
                            val workflow = workflows[product.workflowId] ?: return@mapNotNull null
                            if (query.scopeId != null && workflow.warehouseId != query.scopeId) return@mapNotNull null
                            PeriodRow(stat, product.name, (names[workflow.warehouseId] ?: "—") + " / " + workflow.name,
                                if (product.toDomain().isRoundBox) "باکس" else "عدد")
                        }
                        warehouses.map { it.id to it.name } to PeriodReport(query.scopeId?.let { names[it] } ?: "همه انبارها", range, rows)
                    }
                }
                _state.update { it.copy(scopes = scopes, report = report, loading = false) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.update { it.copy(loading = false, error = e.message ?: "خطا در خواندن گزارش") } }
        }
    }
    fun export(excel: Boolean) {
        val report = _state.value.report ?: return
        if (_state.value.exporting) return
        _state.update { it.copy(exporting = true) }
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { if (excel) PeriodExporter.exportXlsx(app, report) else PeriodExporter.exportPdf(app, report) }
                ReportExporter.shareFile(app, file, if (excel) "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" else "application/pdf")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.update { it.copy(error = e.message ?: "خطا در خروجی") } }
            finally { _state.update { it.copy(exporting = false) } }
        }
    }
    companion object {
        fun factory(app: MoghayeratApplication) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AnalyticsViewModel(app) as T
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(onBack: () -> Unit, vm: AnalyticsViewModel = viewModel(factory = AnalyticsViewModel.factory(MoghayeratApplication.instance))) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(state.error) { state.error?.let { snack.showSnackbar(it); vm.clearError() } }
    val report = state.report
    val summary = remember(report) { report?.summary }
    val byDay = remember(report) { report?.rows.orEmpty().groupBy { it.stat.isoDate }.toSortedMap(reverseOrder())
        .map { (date, rows) -> date to PeriodSummary.from(rows.map { it.stat }) } }
    Scaffold(topBar = { TopAppBar(title = { Text("داشبورد تحلیلی") }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") }
    }) }, snackbarHost = { SnackbarHost(snack) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(state.days == 7, { vm.days(7) }, { Text("۷ روز") })
                    FilterChip(state.days == 30, { vm.days(30) }, { Text("۳۰ روز") })
                    FilterChip(state.days == 1, { vm.days(1) }, { Text("روزانه") })
                }
                OutlinedButton(onClick = {
                    DatePickerDialog(context, { _, y, m, d -> vm.end(LocalDate.of(y,m+1,d)) },
                        state.end.year, state.end.monthValue-1, state.end.dayOfMonth).show()
                }, modifier = Modifier.fillMaxWidth()) { Text("پایان بازه: " + JalaliDateConverter.gregorianToJalaliString(state.end.toString())) }
                Text("فیلتر انبار", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(state.scopeId == null, { vm.select(null) }, { Text("همه") })
                    state.scopes.forEach { (id,name) -> FilterChip(state.scopeId == id, { vm.select(id) }, { Text(name) }) }
                }
            }
            if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (report != null && summary != null) {
                item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(report.scopeName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(JalaliDateConverter.gregorianToJalaliString(report.range.start.toString()) + " تا " + JalaliDateConverter.gregorianToJalaliString(report.range.end.toString()))
                            Text(if(summary.complete == 0) "شمارش پایان ثبت نشده" else "نرخ تطابق: ${(summary.accuracy*100).toInt()}٪", style = MaterialTheme.typography.headlineSmall)
                            LinearProgressIndicator(progress = { summary.accuracy }, modifier = Modifier.fillMaxWidth())
                            Text("رکورد: ${summary.rows} | شمارش پایان: ${summary.complete} | بدون شمارش: ${summary.missing}")
                            Text("مطابق: ${summary.matched}    کسری: ${summary.deficit}    اضافه: ${summary.surplus}")
                            Text("شاخص‌ها بر اساس تعداد رکورد هستند؛ باکس و عدد با هم جمع نمی‌شوند.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ vm.export(true) }, Modifier.weight(1f), enabled = !state.exporting) { Text("Excel (.xlsx)") }
                        OutlinedButton({ vm.export(false) }, Modifier.weight(1f), enabled = !state.exporting) { Text("PDF") }
                    }
                    if(state.exporting) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("روند روزانه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                items(byDay, key = { it.first }) { (date, s) ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(JalaliDateConverter.gregorianToJalaliString(date), fontWeight = FontWeight.Bold)
                            LinearProgressIndicator(progress = { s.accuracy }, modifier = Modifier.fillMaxWidth())
                            Text("مطابق ${s.matched} | کسری ${s.deficit} | اضافه ${s.surplus} | خالی ${s.missing}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (report.rows.isEmpty()) item { Text("در این بازه آماری ثبت نشده است.") }
                item { Text("جزئیات آخرین رکوردها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(report.rows.take(50), key = { it.stat.id }) { row ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(row.productName, fontWeight = FontWeight.Bold)
                            Text(row.scopeName + " • " + row.stat.jalaliDate, style = MaterialTheme.typography.bodySmall)
                            Text("پایان: " + (row.stat.currentStockTotal?.toString() ?: "ثبت نشده") + " " + row.unit + " | مغایرت: " + (row.stat.endCumulativeVariance?.toString() ?: "—"))
                        }
                    }
                }
                if (report.rows.size > 50) item { Text("۵۰ رکورد اخیر نمایش داده شده؛ خروجی شامل همه رکوردهاست.") }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
