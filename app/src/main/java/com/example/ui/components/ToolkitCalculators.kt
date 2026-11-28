package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.util.LiveCurrencyRateSnapshot
import com.example.util.LiveDataResult
import com.example.util.LiveIraqiDataService
import com.example.util.ToolkitStorage
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private enum class CalcMode(val labelAr: String) {
    USD_IQD("الدولار والدينار"),
    INSTALLMENT("الأقساط"),
    GRADE_AVG("حساب المعدل")
}

private fun formatIqdNumber(value: Double): String {
    val formatter = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))
    return formatter.format(value)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IraqiMarketCalculatorCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var calcMode by rememberSaveable { mutableStateOf(CalcMode.USD_IQD) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Calculate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.toolkit_calc_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "تحويل بـ 100$ • الأقساط الشهرية • المعدل والتقدير",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CalcMode.entries.forEach { mode ->
                    val selected = mode == calcMode
                    Surface(
                        onClick = { calcMode = mode },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("calc_mode_${mode.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = mode.labelAr,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            when (calcMode) {
                CalcMode.USD_IQD -> UsdIqdSection(
                    onCopy = { copyTextToClipboard(context, it) }
                )
                CalcMode.INSTALLMENT -> InstallmentSection(
                    onCopy = { copyTextToClipboard(context, it) }
                )
                CalcMode.GRADE_AVG -> GradeAverageSection(
                    onCopy = { copyTextToClipboard(context, it) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsdIqdSection(
    onCopy: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rateText by rememberSaveable {
        mutableStateOf(ToolkitStorage.loadExchangeRatePer100Usd(context).toString())
    }
    var amountText by rememberSaveable { mutableStateOf("100") }
    var usdToIqd by rememberSaveable { mutableStateOf(true) }
    var liveRatesState by remember {
        mutableStateOf<LiveDataResult<LiveCurrencyRateSnapshot>>(LiveDataResult.Loading)
    }

    LaunchedEffect(Unit) {
        liveRatesState = LiveIraqiDataService.fetchLiveUsdRates()
    }

    val ratePer100 = rateText.replace(",", "").toDoubleOrNull()?.coerceAtLeast(1000.0) ?: 150000.0
    val amount = amountText.replace(",", "").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val iqdPerDollar = ratePer100 / 100.0
    val converted = if (usdToIqd) {
        amount * iqdPerDollar
    } else {
        if (iqdPerDollar > 0.0) amount / iqdPerDollar else 0.0
    }
    val formattedResult = if (usdToIqd) {
        "${formatIqdNumber(converted)} د.ع"
    } else {
        "${formatIqdNumber(converted)} $"
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Real live global official USD->IQD feed card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    when (val state = liveRatesState) {
                        LiveDataResult.Loading -> {
                            Text(
                                text = "جاري جلب سعر الصرف الرسمي المباشر...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is LiveDataResult.Error -> {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        is LiveDataResult.Success -> {
                            Text(
                                text = "السعر الرسمي المباشر: 100$ = ${formatIqdNumber(state.data.iqdPer100Usd.toDouble())} د.ع",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "100$ = ${String.format(Locale.US, "%.1f", state.data.eurPer100Usd)} € • ${String.format(Locale.US, "%.0f", state.data.tryPer100Usd)} ₺",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val fetched = (liveRatesState as? LiveDataResult.Success)?.data
                    if (fetched != null) {
                        TextButton(
                            onClick = {
                                rateText = fetched.iqdPer100Usd.toString()
                                ToolkitStorage.saveExchangeRatePer100Usd(context, fetched.iqdPer100Usd)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("apply_live_official_rate")
                        ) {
                            Text("تطبيق")
                        }
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                liveRatesState = LiveDataResult.Loading
                                liveRatesState = LiveIraqiDataService.fetchLiveUsdRates()
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_live_rate_button")
                    ) {
                        if (liveRatesState is LiveDataResult.Loading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "تحديث سعر الصرف المباشر",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = rateText,
            onValueChange = { next ->
                val cleaned = next.filter { it.isDigit() }.take(7)
                rateText = cleaned
                cleaned.toLongOrNull()?.let {
                    if (it >= 10_000L) ToolkitStorage.saveExchangeRatePer100Usd(context, it)
                }
            },
            label = { Text("سعر الصيرفة / الورقة (كل 100$ بالدينار)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("usd_rate_input")
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                132_000L to "132,000 رسمي",
                148_000L to "148,000",
                150_000L to "150,000",
                152_000L to "152,000"
            ).forEach { (preset, label) ->
                FilterChip(
                    selected = rateText.toLongOrNull() == preset,
                    onClick = {
                        rateText = preset.toString()
                        ToolkitStorage.saveExchangeRatePer100Usd(context, preset)
                    },
                    label = { Text(label) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = amountText,
                onValueChange = { next ->
                    amountText = next.filter { it.isDigit() || it == '.' }.take(12)
                },
                label = {
                    Text(if (usdToIqd) "المبلغ بالدولار ($)" else "المبلغ بالدينار (د.ع)")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(1f)
                    .testTag("currency_amount_input")
            )
            OutlinedButton(
                onClick = {
                    usdToIqd = !usdToIqd
                    amountText = if (usdToIqd) "100" else "150000"
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("currency_swap_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = "تبديل العملة",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (usdToIqd) "$ ← د.ع" else "د.ع ← $")
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val quickValues = if (usdToIqd) {
                listOf("25" to "25$", "50" to "50$", "100" to "100$", "500" to "500$", "1000" to "1000$")
            } else {
                listOf(
                    "25000" to "25 ألف",
                    "50000" to "50 ألف",
                    "100000" to "100 ألف",
                    "250000" to "ربع مليون",
                    "1000000" to "مليون"
                )
            }
            quickValues.forEach { (raw, label) ->
                FilterChip(
                    selected = amountText == raw,
                    onClick = { amountText = raw },
                    label = { Text(label) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (usdToIqd) "الصافي بالدينار العراقي" else "الصافي بالدولار الأمريكي",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formattedResult,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("currency_result_text")
                    )
                    Text(
                        text = "الدولار الواحد = ${formatIqdNumber(iqdPerDollar)} د.ع",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onCopy(formattedResult) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.copy_text_desc),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun InstallmentSection(
    onCopy: (String) -> Unit
) {
    var totalPriceText by rememberSaveable { mutableStateOf("1000000") }
    var downPaymentText by rememberSaveable { mutableStateOf("250000") }
    var monthsText by rememberSaveable { mutableStateOf("10") }
    var markupPercentText by rememberSaveable { mutableStateOf("0") }

    val totalPrice = totalPriceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val downPayment = downPaymentText.toDoubleOrNull()?.coerceIn(0.0, totalPrice) ?: 0.0
    val months = monthsText.toIntOrNull()?.coerceIn(1, 120) ?: 1
    val markupPercent = markupPercentText.toDoubleOrNull()?.coerceIn(-90.0, 200.0) ?: 0.0

    val remainingBase = (totalPrice - downPayment).coerceAtLeast(0.0)
    val financedTotal = remainingBase * (1.0 + markupPercent / 100.0)
    val monthlyInstallment = financedTotal / months
    val grandTotal = downPayment + financedTotal

    val summaryText = "القسط الشهري: ${formatIqdNumber(monthlyInstallment)} د.ع لمدة $months شهر"

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = totalPriceText,
                onValueChange = { totalPriceText = it.filter(Char::isDigit).take(10) },
                label = { Text("السعر الكلي (د.ع)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = downPaymentText,
                onValueChange = { downPaymentText = it.filter(Char::isDigit).take(10) },
                label = { Text("المقدمة (د.ع)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = monthsText,
                onValueChange = { monthsText = it.filter(Char::isDigit).take(3) },
                label = { Text("عدد الأشهر") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = markupPercentText,
                onValueChange = { next ->
                    markupPercentText = next.filter { it.isDigit() || it == '.' || it == '-' }.take(6)
                },
                label = { Text("نسبة الفائدة أو الخصم %") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Payments,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "القسط الشهري المطلوب",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${formatIqdNumber(monthlyInstallment)} د.ع / شهر",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "المتبقي بالأقساط: ${formatIqdNumber(financedTotal)} د.ع • الإجمالي: ${formatIqdNumber(grandTotal)} د.ع",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onCopy(summaryText) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.copy_text_desc),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GradeAverageSection(
    onCopy: (String) -> Unit
) {
    var gradeInput by rememberSaveable { mutableStateOf("") }
    var subjectCount by rememberSaveable { mutableIntStateOf(0) }
    val grades = remember { mutableStateListOf<Double>() }

    val average = if (grades.isNotEmpty()) grades.average() else 0.0
    val estimationAr = when {
        grades.isEmpty() -> "أضف درجاتك لحساب التقدير"
        average >= 90.0 -> "امتياز"
        average >= 80.0 -> "جيد جداً"
        average >= 70.0 -> "جيد"
        average >= 60.0 -> "متوسط"
        average >= 50.0 -> "مقبول"
        else -> "بحاجة إلى تحسين"
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = gradeInput,
                onValueChange = { next ->
                    gradeInput = next.filter { it.isDigit() || it == '.' }.take(6)
                },
                label = { Text("درجة المادة (0 - 100)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(1f)
                    .testTag("grade_value_input")
            )
            Button(
                onClick = {
                    val value = gradeInput.toDoubleOrNull()
                    if (value != null && value in 0.0..100.0) {
                        grades.add(value)
                        subjectCount = grades.size
                        gradeInput = ""
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("add_grade_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("إضافة")
            }
        }

        if (grades.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                grades.forEachIndexed { idx, value ->
                    Surface(
                        onClick = {
                            grades.removeAt(idx)
                            subjectCount = grades.size
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "م${idx + 1}: ${formatIqdNumber(value)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "حذف الدرجة",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (grades.isEmpty()) "لم تتم إضافة مواد بعد" else "المعدل النهائي (${grades.size} مواد)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.2f", average)}% • $estimationAr",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    if (grades.isNotEmpty()) {
                        Text(
                            text = "المجموع: ${formatIqdNumber(grades.sum())}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (grades.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            onCopy("المعدل: ${String.format(Locale.US, "%.2f", average)}% ($estimationAr) من ${grades.size} مواد")
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.copy_text_desc),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}
