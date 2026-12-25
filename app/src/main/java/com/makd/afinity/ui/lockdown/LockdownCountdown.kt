package com.makd.afinity.ui.lockdown

import androidx.annotation.PluralsRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makd.afinity.R

@Composable
fun LockdownCountdown(timeLeft: LockdownTimeLeft, modifier: Modifier = Modifier) {
    val daysLeft = lockdownDaysLeftText(timeLeft.days)
    Row(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = daysLeft },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CountdownTile(timeLeft.days, R.plurals.lockdown_unit_days, Modifier.weight(1f))
        CountdownTile(timeLeft.hours, R.plurals.lockdown_unit_hours, Modifier.weight(1f))
        CountdownTile(timeLeft.minutes, R.plurals.lockdown_unit_minutes, Modifier.weight(1f))
        CountdownTile(timeLeft.seconds, R.plurals.lockdown_unit_seconds, Modifier.weight(1f))
    }
}

@Composable
fun lockdownDaysLeftText(days: Int): String =
    if (days > 0) pluralStringResource(R.plurals.lockdown_days_left, days, days)
    else stringResource(R.string.lockdown_last_day)

@Composable
private fun CountdownTile(value: Int, @PluralsRes unitRes: Int, modifier: Modifier = Modifier) {
    val locale = LocalLocale.current.platformLocale
    val numberStyle =
        MaterialTheme.typography.headlineSmall.copy(
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
        )
    val unitStyle = MaterialTheme.typography.bodySmall
    Column(
        modifier =
            modifier
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.medium,
                )
                .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = String.format(locale, "%d", value),
            style = numberStyle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            autoSize =
                TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = numberStyle.fontSize),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = pluralStringResource(unitRes, value),
            style = unitStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = unitStyle.fontSize),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
