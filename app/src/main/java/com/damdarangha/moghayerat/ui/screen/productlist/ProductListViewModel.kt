package com.damdarangha.moghayerat.ui.screen.productlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.damdarangha.moghayerat.MoghayeratApplication
import com.damdarangha.moghayerat.domain.model.Product
import com.damdarangha.moghayerat.domain.model.StatStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * داده آمار هر محصول برای نمایش در کارت.
 */
data class ProductStatInfo(
    val status: StatStatus,
    val startVariance: Int?,
    val endCumulativeVariance: Int?,
    val nightShiftVariance: Int?
)

data class ProductListUiState(
    val workflowName: String = "",
    val products: List<Product> = emptyList(),
    val totalProducts: Int = 0,
    val statStatuses: Map<Long, StatStatus> = emptyMap(),
    val statInfos: Map<Long, ProductStatInfo> = emptyMap(),
    val searchQuery: String = "",
    val todayStatsCount: Int = 0,
    val startCount: Int = 0,
    val endCount: Int = 0,
    val shiftReviewEnabled: Boolean = false,
    val isLoading: Boolean = true
)

class ProductListViewModel(
    private val app: MoghayeratApplication,
    private val workflowId: Long
) : ViewModel() {

    private val _selectedDate = MutableStateFlow<String?>(null)
    val selectedDate = _selectedDate.asStateFlow()
    private var dateJob: kotlinx.coroutines.Job? = null
    private val _searchQuery = MutableStateFlow("")
    private val _statInfos = MutableStateFlow<Map<Long, ProductStatInfo>>(emptyMap())
    private var latestStats: List<com.damdarangha.moghayerat.data.db.entity.DailyStatEntity> = emptyList()
    private val _workflowName = MutableStateFlow("")
    private val _shiftReviewEnabled = MutableStateFlow(false)
    private val _totalProducts = MutableStateFlow(0)

    /** جلوگیری از race condition بین refreshهای همزمان */
    private val refreshMutex = Mutex()

    private val productsFlow =
        app.productRepository.observeActiveProductsByWorkflow(workflowId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * ترکیب دو triple-flow به‌منظور پشتیبانی از ۶ فلو در combine
     * (kotlinx.coroutines فقط ۵ فلو را در overload تایپ‌شده پشتیبانی می‌کند)
     */
    private data class UiA(
        val products: List<Product>,
        val query: String,
        val infos: Map<Long, ProductStatInfo>
    )

    private data class UiB(
        val wfName: String,
        val shiftReview: Boolean,
        val total: Int
    )

    val uiState: StateFlow<ProductListUiState> = combine(
        combine(productsFlow, _searchQuery, _statInfos) { p, q, i -> UiA(p, q, i) },
        combine(_workflowName, _shiftReviewEnabled, _totalProducts) { w, s, t -> UiB(w, s, t) }
    ) { a, b ->
        val products = a.products
        val query = a.query
        val infos = a.infos
        val wfName = b.wfName
        val shiftReview = b.shiftReview
        val total = b.total

        val filtered = if (query.isBlank()) products
        else products.filter { it.name.contains(query, ignoreCase = true) }

        val statuses = infos.mapValues { it.value.status }
        val startCount = infos.count { it.value.startVariance != null }
        val endCount = infos.count { it.value.endCumulativeVariance != null }

        val sortedProducts = if (shiftReview) {
            filtered.sortedByDescending { product ->
                val info = infos[product.id]
                when {
                    info == null || info.status == StatStatus.NOT_REGISTERED -> 0
                    info.nightShiftVariance != null && info.nightShiftVariance != 0 -> 3
                    info.status == StatStatus.DRAFT -> 2
                    else -> 1
                }
            }
        } else filtered

        ProductListUiState(
            workflowName = wfName,
            products = sortedProducts,
            totalProducts = total,
            statStatuses = statuses,
            statInfos = infos,
            searchQuery = query,
            todayStatsCount = startCount,
            startCount = startCount,
            endCount = endCount,
            shiftReviewEnabled = shiftReview,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProductListUiState()
    )

    init {
        loadWorkflowName()
        loadStatStatuses()
        // شمارش کل محصولات از لیست اصلی (نه فیلترشده)
        viewModelScope.launch {
            productsFlow.collect { products ->
                _totalProducts.value = products.size
                refreshFromList(latestStats)
            }
        }
    }

    private fun loadWorkflowName() {
        viewModelScope.launch {
            val workflow = app.workflowRepository.getById(workflowId)
            _workflowName.value = workflow?.name ?: ""
        }
    }

    private fun loadStatStatuses() {
        viewModelScope.launch {
            if (_selectedDate.value == null) {
                val activeDate = app.dailyStatRepository.getActiveDate()
                if (_selectedDate.value == null) selectDate(activeDate)
            }
        }
    }

    fun selectDate(date: String) {
        LocalDate.parse(date)
        if (_selectedDate.value == date && dateJob?.isActive == true) return
        dateJob?.cancel()
        latestStats = emptyList()
        _statInfos.value = emptyMap()
        _selectedDate.value = date
        dateJob = viewModelScope.launch {
            app.dailyStatRepository.observeStatsForDate(date).collect { stats -> refreshFromList(stats) }
        }
    }

    /**
     * به‌روزرسانی وضعیت‌ها از لیست آمار (بدون N+1 query).
     */
    private fun refreshFromList(stats: List<com.damdarangha.moghayerat.data.db.entity.DailyStatEntity>) {
        latestStats = stats
        val infos = mutableMapOf<Long, ProductStatInfo>()
        val statsByProduct = stats.associateBy { it.productId }

        productsFlow.value.forEach { product ->
            val stat = statsByProduct[product.id]
            infos[product.id] = if (stat == null) {
                ProductStatInfo(StatStatus.NOT_REGISTERED, null, null, null)
            } else {
                val hasStartVariance = stat.startVariance != null
                val hasEndVariance = stat.endCumulativeVariance != null
                val hasNightVariance = stat.nightShiftVariance != null
                val status = when {
                    stat.isFinalized -> StatStatus.FINALIZED
                    hasEndVariance && stat.closingVariance != 0 -> StatStatus.HAS_VARIANCE
                    hasStartVariance || hasEndVariance || hasNightVariance -> StatStatus.REGISTERED
                    else -> StatStatus.DRAFT
                }
                ProductStatInfo(
                    status = status,
                    startVariance = stat.startVariance,
                    endCumulativeVariance = stat.endCumulativeVariance,
                    nightShiftVariance = stat.nightShiftVariance
                )
            }
        }
        _statInfos.value = infos
    }

    fun refreshStatStatuses() {
        val date = _selectedDate.value
        if (date == null) loadStatStatuses() else if (dateJob?.isActive != true) selectDate(date)
    }
    fun updateSearchQuery(query: String) {
        _searchQuery.update { query }
    }

    fun toggleShiftReview() {
        _shiftReviewEnabled.update { !it }
    }

    companion object {
        fun factory(app: MoghayeratApplication, workflowId: Long): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ProductListViewModel(app, workflowId) as T
                }
            }
    }
}
