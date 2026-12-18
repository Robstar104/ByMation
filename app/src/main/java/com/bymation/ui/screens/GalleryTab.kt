package com.bymation.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bymation.data.Template
import com.bymation.data.Templates
import com.bymation.data.newId
import com.bymation.ui.LocalNavigator
import com.bymation.ui.components.AppIcons
import com.bymation.ui.components.SectionLabel
import com.bymation.ui.glass.pressEffect
import com.bymation.ui.glass.tileSheen
import com.bymation.ui.openEditor
import com.bymation.ui.theme.ByType
import com.bymation.ui.theme.tileBrush
import com.bymation.ui.theme.tileColors
import com.kyant.shapes.RoundedRectangle
import com.bymation.ui.components.LargeTitle

@Composable
fun GalleryTab(contentPadding: PaddingValues) {
    val direction = LocalLayoutDirection.current
    val start = contentPadding.calculateStartPadding(direction)
    val end = contentPadding.calculateEndPadding(direction)
    val sections = remember { Templates.groupBy { it.section } }

    LazyColumn(
        contentPadding = PaddingValues(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "title") {
            LargeTitle("Galerie", subtitle = "Vorlagen antippen, anpassen, fertig", modifier = Modifier.padding(start = start, end = end))
        }
        item(key = "hero") {
            AutoReplyHero(Modifier.padding(start = start, end = end, bottom = 6.dp))
        }
        sections.forEach { (section, templates) ->
            item(key = "label-$section") {
                SectionLabel(section, Modifier.padding(start = start))
            }
            item(key = "row-$section") {
                LazyRow(
                    contentPadding = PaddingValues(start = start, end = end, top = 4.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(templates, key = { it.title }) { template -> TemplateCard(template) }
                }
            }
        }
    }
}

@Composable
private fun TemplateCard(template: Template) {
    val navigator = LocalNavigator.current
    val preview = template.preview
    val shape = RoundedRectangle(26.dp)
    val interaction = remember { MutableInteractionSource() }
    val glow = tileColors(preview.color).second
    Box(
        Modifier
            .width(232.dp)
            .height(156.dp)
            .pressEffect(interaction, 0.95f)
            .shadow(14.dp, shape, ambientColor = glow, spotColor = glow)
            .clip(shape)
            .background(tileBrush(preview.color))
            .tileSheen(shape)
            .clickable(interaction, indication = null) {
                val fresh = template.build().copy(id = newId(), createdAt = System.currentTimeMillis())
                navigator.openEditor(fresh, isNew = true)
            }
            .padding(16.dp),
    ) {
        Column(Modifier.fillMaxHeight()) {
            Icon(AppIcons.get(preview.icon), null, tint = Color.White, modifier = Modifier.size(28.dp))
            Spacer(Modifier.weight(1f))
            Text(template.title, style = ByType.headline, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                template.description,
                style = ByType.footnote,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(30.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.26f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, "Hinzufügen", tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}
