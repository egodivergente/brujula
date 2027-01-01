package es.brujula.jitai.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.brujula.jitai.core.designsystem.BrujulaTagPill
import es.brujula.jitai.core.model.NoticeRating

/** Las tres respuestas posibles a «¿qué te pareció este aviso?». Volver a tocar la elegida la quita. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NoticeRatingPills(
    rating: NoticeRating?,
    onRate: (NoticeRating?) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NoticeRating.entries.forEach { option ->
            val isSelected = option == rating
            BrujulaTagPill(
                label = option.label,
                selected = isSelected,
                onClick = { onRate(if (isSelected) null else option) },
                modifier = Modifier.semantics {
                    role = Role.RadioButton
                    selected = isSelected
                }
            )
        }
    }
}
