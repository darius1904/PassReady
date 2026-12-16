package com.example.passready.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.passready.data.model.VisaCategory
import com.example.passready.ui.theme.PassReadyTheme
import com.example.passready.ui.theme.StatusBlue
import com.example.passready.ui.theme.StatusBlueSoft
import com.example.passready.ui.theme.StatusDarkRed
import com.example.passready.ui.theme.StatusGray
import com.example.passready.ui.theme.StatusGraySoft
import com.example.passready.ui.theme.StatusGreen
import com.example.passready.ui.theme.StatusGreenSoft
import com.example.passready.ui.theme.StatusLightBlue
import com.example.passready.ui.theme.StatusLightBlueSoft
import com.example.passready.ui.theme.StatusRed
import com.example.passready.ui.theme.StatusRedSoft
import com.example.passready.ui.theme.StatusYellow
import com.example.passready.ui.theme.StatusYellowSoft

/** The colours for one visa category. */
@Immutable
data class StatusColors(
    val accent: Color,     // chip background, left stripe
    val onAccent: Color,   // text on the chip
    val soft: Color,       // card background
)

/** Green visa-free, red visa required, yellow on arrival, blue eTA, light blue eVisa. */
@Composable
fun VisaCategory.colors(): StatusColors {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    fun soft(light: Color, accent: Color) = if (dark) accent.copy(alpha = 0.18f) else light
    return when (this) {
        VisaCategory.VisaFree -> StatusColors(StatusGreen, Color.White, soft(StatusGreenSoft, StatusGreen))
        VisaCategory.VisaRequired -> StatusColors(StatusRed, Color.White, soft(StatusRedSoft, StatusRed))
        VisaCategory.VisaOnArrival -> StatusColors(StatusYellow, Color(0xFF3A2C00), soft(StatusYellowSoft, StatusYellow))
        VisaCategory.Eta -> StatusColors(StatusBlue, Color.White, soft(StatusBlueSoft, StatusBlue))
        VisaCategory.EVisa -> StatusColors(StatusLightBlue, Color(0xFF06324A), soft(StatusLightBlueSoft, StatusLightBlue))
        VisaCategory.NotAdmitted -> StatusColors(StatusDarkRed, Color.White, soft(StatusRedSoft, StatusDarkRed))
        VisaCategory.Other -> StatusColors(StatusGray, Color.White, soft(StatusGraySoft, StatusGray))
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** A small pill with the category name, e.g. "● Visa-free". */
@Composable
fun StatusChip(category: VisaCategory, modifier: Modifier = Modifier, text: String = category.label) {
    val colors = category.colors()
    Row(
        modifier = modifier
            .background(colors.accent, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(colors.onAccent, CircleShape)
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.onAccent,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun StatusChipPreview() {
    PassReadyTheme {
        Row(Modifier.padding(8.dp)) {
            VisaCategory.entries.take(5).forEach {
                StatusChip(it, Modifier.padding(end = 6.dp))
            }
        }
    }
}
