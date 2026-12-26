package com.makd.afinity.ui.item.components.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.R
import com.makd.afinity.data.models.media.AfinityBook
import com.makd.afinity.data.models.media.AfinityBoxSet
import com.makd.afinity.data.models.media.AfinityEpisode
import com.makd.afinity.data.models.media.AfinityItem
import com.makd.afinity.data.models.media.AfinityMovie
import com.makd.afinity.data.models.media.AfinityMusicVideo
import com.makd.afinity.data.models.media.AfinityPerson
import com.makd.afinity.data.models.media.AfinitySeason
import com.makd.afinity.data.models.media.AfinityShow
import com.makd.afinity.data.models.media.AfinityVideo
import com.makd.afinity.ui.components.AsyncImage
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.theme.CardDimensions.portraitWidth
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.tvFocusRing
import org.jellyfin.sdk.model.api.PersonKind

fun AfinityItem.displayPeople(): List<AfinityPerson> =
    when (this) {
        is AfinityMovie -> people
        is AfinityShow -> people
        is AfinitySeason -> people
        is AfinityEpisode -> people
        is AfinityVideo -> people
        is AfinityMusicVideo -> people
        is AfinityBoxSet -> people
        is AfinityBook -> people
        else -> emptyList()
    }

fun AfinityItem.peopleOfKind(kind: PersonKind): List<AfinityPerson> =
    displayPeople().filter { it.type == kind }.distinctBy { it.id to it.role }

@Composable
fun CastSection(
    item: AfinityItem,
    onPersonClick: ((AfinityPerson) -> Unit)? = {},
    widthSizeClass: WindowWidthSizeClass,
    cardWidth: Dp? = null,
) {
    PeopleRow(
        title = stringResource(R.string.cast_section_title),
        people = item.peopleOfKind(PersonKind.ACTOR),
        onPersonClick = onPersonClick,
        widthSizeClass = widthSizeClass,
        cardWidth = cardWidth,
    )
}

@Composable
fun GuestStarSection(
    item: AfinityItem,
    onPersonClick: ((AfinityPerson) -> Unit)? = {},
    widthSizeClass: WindowWidthSizeClass,
    cardWidth: Dp? = null,
) {
    PeopleRow(
        title = stringResource(R.string.guest_stars_section_title),
        people = item.peopleOfKind(PersonKind.GUEST_STAR),
        onPersonClick = onPersonClick,
        widthSizeClass = widthSizeClass,
        cardWidth = cardWidth,
    )
}

@Composable
fun CreditsSection(
    title: String,
    people: List<AfinityPerson>,
    onPersonClick: ((AfinityPerson) -> Unit)?,
    widthSizeClass: WindowWidthSizeClass,
    roleText: @Composable (AfinityPerson) -> String,
) {
    PeopleRow(
        title = title,
        people = people,
        onPersonClick = onPersonClick,
        widthSizeClass = widthSizeClass,
        roleText = roleText,
    )
}

@Composable
private fun PeopleRow(
    title: String,
    people: List<AfinityPerson>,
    onPersonClick: ((AfinityPerson) -> Unit)?,
    widthSizeClass: WindowWidthSizeClass,
    roleText: @Composable (AfinityPerson) -> String = { person ->
        if (person.role.isNotEmpty()) stringResource(R.string.cast_role_format, person.role) else ""
    },
    cardWidth: Dp? = null,
) {
    if (people.isEmpty()) return

    val shownWidth = cardWidth ?: widthSizeClass.portraitWidth

    Column(verticalArrangement = Arrangement.spacedBy(CardDimensions.RowTitleGap)) {
        DetailSectionTitle(text = title)

        CardRow {
            items(people, key = { "${it.id}|${it.type}|${it.role}" }) { person ->
                CastMemberCard(
                    person = person,
                    onPersonClick = onPersonClick,
                    cardWidth = shownWidth,
                    roleText = roleText(person),
                )
            }
        }
    }
}

@Composable
private fun CastMemberCard(
    person: AfinityPerson,
    onPersonClick: ((AfinityPerson) -> Unit)? = {},
    cardWidth: Dp,
    roleText: String,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier =
            Modifier.width(cardWidth)
                .then(
                    if (onPersonClick != null) {
                        Modifier.clickable(
                            indication = null,
                            interactionSource = interactionSource,
                            role = Role.Button,
                        ) {
                            onPersonClick(person)
                        }
                    } else {
                        Modifier
                    },
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AsyncImage(
            imageUrl = person.image.uri?.toString(),
            contentDescription = person.name,
            blurHash = person.image.blurHash,
            targetWidth = cardWidth,
            targetHeight = cardWidth,
            modifier =
                Modifier.size(cardWidth)
                    .tvFocusRing(interactionSource, CircleShape)
                    .clip(CircleShape),
            contentScale = ContentScale.Crop,
            placeholder = painterResource(id = R.drawable.ic_person_placeholder),
            error = painterResource(id = R.drawable.ic_person_placeholder),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement =
                Arrangement.spacedBy(if (LocalIsTelevision.current) 0.dp else 4.dp),
        ) {
            Text(
                text = person.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )

            Text(
                text = roleText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier =
                    Modifier.height(CardDimensions.textHeight(MaterialTheme.typography.bodySmall)),
            )
        }
    }
}
