package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colours of the design's ".tag" chips (docs/design/quota-shop). */
enum class QuotaChipTone(val fill: Color, val border: Color, val text: Color) {
    GREEN(Color(0xFFDFF8D0), Color(0xFF6CC24A), Color(0xFF1F5A10)),
    YELLOW(Color(0xFFFFF3C4), Color(0xFFE0A100), Color(0xFF7A4D00)),
    BLUE(Color(0xFFDCEBFF), Color(0xFF6AA4F0), Color(0xFF0D3A7A)),
    PINK(Color(0xFFFFE3EE), Color(0xFFFF4F8A), Color(0xFF8A1F55)),
    RED(Color(0xFFFFE0E0), Color(0xFFF08A8A), Color(0xFF8A1A22)),
    GREY(Color(0xFFEEF3FA), Color(0xFFB9C9DE), Color(0xFF4F6F96))
}

/** What a chip shows before its text. */
enum class QuotaChipIcon { NONE, INFINITY, COIN, TICKET }

/** A small rounded chip: 2dp border, 12sp extra-bold text, optional leading icon. */
@Composable
fun QuotaChip(text: String, tone: QuotaChipTone, modifier: Modifier = Modifier, icon: QuotaChipIcon = QuotaChipIcon.NONE) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier.heightIn(min = 24.dp).background(tone.fill, shape).border(2.dp, tone.border, shape)
            .padding(horizontal = 10.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when (icon) {
            QuotaChipIcon.NONE -> Unit
            QuotaChipIcon.INFINITY -> Icon(Icons.Rounded.AllInclusive, null, tint = tone.text, modifier = Modifier.size(15.dp))
            QuotaChipIcon.COIN -> A1CoinIcon(size = 15.dp)
            QuotaChipIcon.TICKET -> Icon(Icons.Rounded.ConfirmationNumber, null, tint = Color(0xFFFF4F7B), modifier = Modifier.size(17.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
            fontWeight = FontWeight.ExtraBold,
            color = tone.text,
            maxLines = 1,
            softWrap = false
        )
    }
}
