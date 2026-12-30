package com.makd.afinity.ui.item.components.shared

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.common.DetailLayout
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.ui.components.richtext.richTextFromHtml
import com.makd.afinity.ui.components.richtext.toAnnotatedString
import com.makd.afinity.ui.tv.item.TvOverview
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.htmlToAnnotatedString
import org.jellyfin.sdk.model.api.PersonKind

@Composable
fun OverviewSection(item: AfinityItem) {
    OverviewSection(overview = item.overview)
}

@Composable
fun OverviewSection(
    overview: String,
    modifier: Modifier = Modifier,
    collapsedLines: Int = 3,
    isRichText: Boolean = false,
) {
    if (LocalIsTelevision.current) {
        if (overview.isNotBlank()) TvOverview(overview = overview, modifier = modifier)
        return
    }

    var isExpanded by remember { mutableStateOf(false) }
    var isEllipsized by remember { mutableStateOf(false) }

    val linkColor = MaterialTheme.colorScheme.primary
    val annotatedOverview =
        remember(overview, linkColor, isRichText) {
            if (isRichText) {
                richTextFromHtml(overview).toAnnotatedString(linkColor)
            } else if (
                overview.contains("<a ", ignoreCase = true) ||
                    overview.contains("</a>", ignoreCase = true) ||
                    overview.contains("<br", ignoreCase = true) ||
                    overview.contains("<p", ignoreCase = true) ||
                    overview.contains("<i>", ignoreCase = true) ||
                    overview.contains("<b>", ignoreCase = true)
            ) {
                htmlToAnnotatedString(overview, linkColor)
            } else {
                null
            }
        }

    if (overview.isNotEmpty()) {
        Column(modifier = modifier) {
            val isModern = LocalDetailLayout.current == DetailLayout.MODERN
            val textStyle =
                if (isModern) MaterialTheme.typography.bodyMedium
                else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            val textColor =
                if (isModern) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onBackground
            val textMaxLines = if (isExpanded) Int.MAX_VALUE else collapsedLines
            val textOverflow = if (isExpanded) TextOverflow.Visible else TextOverflow.Ellipsis
            val onTextLayout: (TextLayoutResult) -> Unit = { result ->
                if (!isExpanded) {
                    isEllipsized = result.hasVisualOverflow
                }
            }

            if (annotatedOverview != null) {
                Text(
                    text = annotatedOverview,
                    style = textStyle,
                    color = textColor,
                    maxLines = textMaxLines,
                    overflow = textOverflow,
                    modifier = Modifier.animateContentSize(),
                    onTextLayout = onTextLayout,
                )
            } else {
                Text(
                    text = overview,
                    style = textStyle,
                    color = textColor,
                    maxLines = textMaxLines,
                    overflow = textOverflow,
                    modifier = Modifier.animateContentSize(),
                    onTextLayout = onTextLayout,
                )
            }

            if (isEllipsized || isExpanded) {
                Spacer(modifier = Modifier.height(4.dp))

                val interactionSource = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier.clickable(
                                indication = null,
                                interactionSource = interactionSource,
                                role = Role.Button,
                            ) {
                                isExpanded = !isExpanded
                            }
                            .padding(vertical = 4.dp),
                ) {
                    Text(
                        text =
                            if (isExpanded) stringResource(R.string.action_see_less)
                            else stringResource(R.string.action_see_more),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    Icon(
                        painter =
                            if (isExpanded) painterResource(id = R.drawable.ic_keyboard_arrow_up)
                            else painterResource(id = R.drawable.ic_keyboard_arrow_down),
                        contentDescription =
                            if (isExpanded) stringResource(R.string.cd_collapse)
                            else stringResource(R.string.cd_expand),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun TaglineSection(item: AfinityItem) {
    val tagline =
        when (item) {
            is AfinityMovie -> item.tagline
            is AfinityShow -> item.tagline
            is AfinityMusicVideo -> item.tagline
            else -> null
        }

    tagline
        ?.takeIf { it.isNotBlank() }
        ?.let { taglineText ->
            Text(
                text = taglineText,
                style =
                    MaterialTheme.typography.bodyLarge.copy(
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Medium,
                    ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
}

@Composable
fun DirectorSection(item: AfinityItem) {
    CreditLine(
        people = item.peopleOfKind(PersonKind.DIRECTOR),
        pluralRes = R.plurals.director_prefix,
    )
}

@Composable
fun WriterSection(item: AfinityItem) {
    CreditLine(people = item.peopleOfKind(PersonKind.WRITER), pluralRes = R.plurals.writers_prefix)
}

@Composable
fun ProducerSection(item: AfinityItem) {
    CreditLine(
        people = item.peopleOfKind(PersonKind.PRODUCER),
        pluralRes = R.plurals.producers_prefix,
    )
}

@Composable
private fun CreditLine(people: List<AfinityPerson>, pluralRes: Int) {
    val named = people.distinctBy { it.id }
    if (named.isEmpty()) return

    Text(
        text =
            pluralStringResource(
                pluralRes,
                named.size,
                named.joinToString(", ") { it.name },
            ),
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
