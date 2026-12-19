package com.damdarangha.moghayerat.ui.screen.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.damdarangha.moghayerat.MoghayeratApplication
import com.damdarangha.moghayerat.R
import com.damdarangha.moghayerat.domain.model.Workflow
import com.damdarangha.moghayerat.ui.theme.GroupDateBg
import com.damdarangha.moghayerat.ui.theme.GroupDateColor
import com.damdarangha.moghayerat.ui.theme.GroupMilkBg
import com.damdarangha.moghayerat.ui.theme.GroupMilkColor
import com.damdarangha.moghayerat.ui.theme.GroupSterileBg
import com.damdarangha.moghayerat.ui.theme.GroupSterileColor
import com.damdarangha.moghayerat.ui.theme.GroupYoghurtBg
import com.damdarangha.moghayerat.ui.theme.GroupYoghurtColor
import com.damdarangha.moghayerat.ui.theme.HeroGradientEnd
import com.damdarangha.moghayerat.ui.theme.HeroGradientStart

/**
 * صفحه اصلی برنامه - داشبورد با کارت‌های گردش کار
 */
@Composable
fun HomeScreen(
    onWorkflowClick: (Workflow) -> Unit,
    onReportsClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onWorkflowManagementClick: () -> Unit,
    onBackupClick: () -> Unit,
    onAnalyticsClick: () -> Unit = {},
    onAuditClick: () -> Unit = {},
    onWarehousesClick: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.factory(MoghayeratApplication.instance)
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedWarehouse = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<Long?>(null) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshDate() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val visible = remember(state.workflows, selectedWarehouse.value) {
        state.workflows.filter { selectedWarehouse.value == null || it.warehouseId == selectedWarehouse.value }
    }
    val totals = remember(visible) { Triple(visible.sumOf { it.totalProducts }, visible.sumOf { it.startCount }, visible.sumOf { it.endCount }) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("مغایرت‌گیر دامداران", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(state.todayJalali, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Image(painterResource(R.drawable.ic_logo), "لوگوی دامداران", Modifier.size(44.dp), contentScale = ContentScale.Fit)
            }
        }
        item(key = "warehouse") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("انبار فعال", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                androidx.compose.material3.TextButton(onClick = onWarehousesClick) { Text("مدیریت انبارها") }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selectedWarehouse.value == null, { selectedWarehouse.value = null }, { Text("همه") })
                state.warehouses.forEach { warehouse ->
                    FilterChip(selectedWarehouse.value == warehouse.id, { selectedWarehouse.value = warehouse.id }, { Text(warehouse.name) })
                }
            }
        }
        item(key = "summary") {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("وضعیت آمارگیری", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatItem("محصولات", totals.first)
                        StatItem("اول کار", totals.second)
                        StatItem("آخر کار", totals.third)
                    }
                    val progress = if (totals.first == 0) 0f else (totals.third.toFloat()/totals.first).coerceIn(0f,1f)
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text("پیشرفت شمارش پایان: ${(progress*100).toInt().toPersian()}٪", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onAnalyticsClick, modifier = Modifier.fillMaxWidth()) { Text("داشبورد تحلیلی و خروجی گزارش") }
                }
            }
        }
        item(key = "workflows-title") {
            Text("گردش کارهای آمارگیر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (!state.isLoading && visible.isEmpty()) item(key = "empty") {
            Text("برای این انبار گردش کار فعالی وجود ندارد.")
        }
        items(visible, key = { "workflow_" + it.id }) { workflow ->
            WorkflowCard(workflowName = workflow.name, workflowId = workflow.id, totalProducts = workflow.totalProducts,
                registeredCount = workflow.registeredToday, startCount = workflow.startCount, endCount = workflow.endCount,
                onClick = { onWorkflowClick(Workflow(id = workflow.id, name = workflow.name, warehouseId = workflow.warehouseId)) })
        }
        item(key = "quick") {
            Text("دسترسی سریع", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            QuickAccessGrid(onReportsClick = onReportsClick, onHistoryClick = onHistoryClick,
                onBackupClick = onBackupClick, onWorkflowManagementClick = onWorkflowManagementClick)
            OutlinedButton(onClick = onAuditClick, modifier = Modifier.fillMaxWidth()) { Text("تاریخچه تغییرات") }
        }
    }
}

/**
 * کارت Hero - کارت معرفی بزرگ با گرادیان آبی
 */
@Composable
private fun HeroCard(
    title: String,
    subtitle: String,
    dateText: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(HeroGradientStart, HeroGradientEnd)
                    )
                )
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = 20.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        lineHeight = 18.sp,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    // کپسول سفید تاریخ شمسی
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Image(
                    painter = painterResource(id = R.drawable.ic_logo),
                    contentDescription = "لوگو",
                    modifier = Modifier.height(72.dp).aspectRatio(1f),
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.Center
                )
            }
        }
    }
}

/**
 * کارت گردش کار - نمایش نام، تعداد محصولات، ثبت‌شده اول کار/آخر کار، باقی‌مانده و درصد پیشرفت
 */
@Composable
private fun WorkflowCard(
    workflowName: String,
    workflowId: Long,
    totalProducts: Int,
    registeredCount: Int,
    startCount: Int = 0,
    endCount: Int = 0,
    onClick: () -> Unit
) {
    val totalCount = totalProducts
    val remainingCount = (totalCount - endCount).coerceAtLeast(0)
    // درصد پیشرفت بر اساس آخر کار است (مرحله کامل‌تر)
    val progress = if (totalCount > 0) endCount.toFloat() / totalCount else 0f

    // رنگ کارت بر اساس نام گردش کار
    val (cardBg, accentColor) = when (workflowName) {
        "استریل" -> GroupSterileBg to GroupSterileColor
        "دبه و خرما" -> GroupYoghurtBg to GroupYoghurtColor
        else -> GroupMilkBg to GroupMilkColor
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // دایره آیکون
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = workflowName,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // نام و آمار
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workflowName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatItem("کل محصولات", totalCount)
                        StatItem("اول کار", startCount)
                        StatItem("آخر کار", endCount)
                        StatItem("باقی‌مانده", remainingCount)
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "باز کردن",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // نوار پیشرفت
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = accentColor,
                trackColor = accentColor.copy(alpha = 0.2f)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "پیشرفت آخر کار: ${(progress * 100).toInt().toPersian()}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun StatItem(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toPersian(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp
        )
    }
}

/**
 * شبکه ۲×۲ دسترسی سریع
 */
@Composable
private fun QuickAccessGrid(
    onReportsClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onBackupClick: () -> Unit,
    onWorkflowManagementClick: () -> Unit
) {
    val items = listOf(
        QuickAccessItem("تاریخچه", Icons.Default.History, GroupSterileColor, GroupSterileBg, onHistoryClick),
        QuickAccessItem("گزارش‌ها", Icons.Default.Assessment, GroupDateColor, GroupDateBg, onReportsClick),
        QuickAccessItem("پشتیبان", Icons.Default.Backup, GroupMilkColor, GroupMilkBg, onBackupClick),
        QuickAccessItem("مدیریت گردش کار", Icons.Default.Inventory2, GroupYoghurtColor, GroupYoghurtBg, onWorkflowManagementClick)
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickAccessCard(items[0], Modifier.weight(1f))
            QuickAccessCard(items[1], Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickAccessCard(items[2], Modifier.weight(1f))
            QuickAccessCard(items[3], Modifier.weight(1f))
        }
    }
}

private data class QuickAccessItem(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val iconColor: Color,
    val bgColor: Color,
    val onClick: () -> Unit
)

@Composable
private fun QuickAccessCard(
    item: QuickAccessItem,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = item.bgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        onClick = item.onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(item.iconColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp
            )
        }
    }
}

// تابع کمکی برای اعداد فارسی
private fun Int.toPersian(): String {
    val persianDigits = arrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    return this.toString().map { c ->
        if (c.isDigit()) persianDigits[c - '0'] else c
    }.joinToString("")
}
