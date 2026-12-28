package com.makd.afinity.ui.home.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.makd.afinity.ui.components.CardRow
import com.makd.afinity.ui.theme.CardDimensions
import com.makd.afinity.ui.tv.components.LocalTvCardQueue
import com.makd.afinity.ui.utils.LocalIsTelevision
import com.makd.afinity.ui.utils.shimmerEffect

private const val SKELETON_COUNT = 6
private const val TV_SKELETON_COUNT = 10

@Composable
fun MediaRowSkeleton(
    cardWidth: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    itemCount: Int = if (LocalIsTelevision.current) TV_SKELETON_COUNT else SKELETON_COUNT,
    aspectRatio: Float = CardDimensions.ASPECT_RATIO_PORTRAIT,
    showText: Boolean = true,
) {
    CompositionLocalProvider(LocalTvCardQueue provides null) {
        CardRow(modifier = modifier.height(height)) {
            items(itemCount) {
                Column(modifier = Modifier.width(cardWidth)) {
                    Card(
                        modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxSize().shimmerEffect())
                    }

                    if (showText) {
                        Spacer(modifier = Modifier.height(CardDimensions.CardTextSpacing))

                        Box(
                            modifier = Modifier.fillMaxWidth().height(CardDimensions.titleLine),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Box(
                                modifier =
                                    Modifier.fillMaxWidth(0.8f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .shimmerEffect(),
                            )
                        }

                        Box(
                            modifier = Modifier.fillMaxWidth().height(CardDimensions.metadataLine),
                            contentAlignment = Alignment.TopStart,
                        ) {
                            Box(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(
                                            CardDimensions.textHeight(
                                                MaterialTheme.typography.bodySmall,
                                            ),
                                        ),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Box(
                                    modifier =
                                        Modifier.fillMaxWidth(0.45f)
                                            .height(12.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .shimmerEffect(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
