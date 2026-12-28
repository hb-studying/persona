package persona.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import persona.core.designsystem.JIconButton
import persona.core.designsystem.MessageContextGroup
import persona.core.designsystem.PersonaTheme
import persona.core.designsystem.Tokens
import persona.core.designsystem.icons.PersonaIcons
import persona.core.domain.MessageContext
import persona.core.navigation.MessageJumps

/** The preview and its remove button have separate touch targets. Sent quotes only have the preview. */
@Composable
internal fun MinimalQuoteCard(
    label: String,
    body: String,
    messageId: String,
    compact: Boolean,
    lines: Int,
    onRemove: (() -> Unit)?,
) {
    val session = LocalChatRowActions.current?.session
    val jump = if (session != null && messageId.isNotBlank()) {
        Modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.chat_quote_jump)) {
            MessageJumps.request(session.machineId, session.sessionId, messageId)
        }
    } else Modifier
    val palette = PersonaTheme.palette
    val type = PersonaTheme.type
    val inset = Tokens.Space.s
    val rule = Tokens.Space.xs
    val preview = remember(body) {
        // Skip empty paragraphs without laying out the whole source in the composer.
        body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.take(SENT_QUOTE_LINES + 1).joinToString("\n")
    }
    Row(
        Modifier.fillMaxWidth().clip(PersonaTheme.shapes.controlShape).background(palette.sunken)
            .drawBehind {
                val x = if (layoutDirection == LayoutDirection.Ltr) inset.toPx() else size.width - inset.toPx()
                drawLine(palette.accent, Offset(x, inset.toPx()), Offset(x, size.height - inset.toPx()),
                    strokeWidth = rule.toPx(), cap = StrokeCap.Round)
            },
    ) {
        Column(
            Modifier.weight(1f).heightIn(min = Tokens.MinTouch.android).then(jump)
                .padding(start = Tokens.Space.l, top = inset, bottom = inset, end = inset),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.xxs, androidx.compose.ui.Alignment.CenterVertically),
        ) {
            val title = if (compact && preview.isNotEmpty()) {
                stringResource(R.string.chat_label_value, label, preview.substringBefore('\n'))
            } else label
            Text(title, style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = palette.ink,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!compact && preview.isNotEmpty()) {
                Text(preview, style = type.callout, color = palette.ink2, maxLines = lines.coerceIn(1, SENT_QUOTE_LINES),
                    overflow = TextOverflow.Ellipsis)
            }
        }
        if (onRemove != null) {
            JIconButton(PersonaIcons.close, stringResource(R.string.chat_quote_remove), onRemove,
                Modifier.size(Tokens.MinTouch.android).drawBehind {
                    drawCircle(palette.surfaceStrong, radius = size.minDimension / 3f)
                }, raised = false, tint = palette.ink)
        }
    }
}

/** Keep ordinary context groups and older quotes without an address readable in their original viewer. */
@Composable
internal fun UserMessageContexts(contexts: List<MessageContext>, id: String, onOpen: (String) -> Unit) {
    if (contexts.isEmpty()) return
    if (!PersonaTheme.isMinimal || LocalChatRowActions.current == null) {
        MessageContextGroup(contexts, id, onOpen)
        return
    }
    var start = 0
    for ((index, context) in contexts.withIndex()) {
        if (context.kind != ChatLinkContext.QUOTE || !context.url.isNullOrBlank() || context.attributes["msg"].isNullOrBlank()) continue
        if (index > start) MessageContextGroup(contexts.subList(start, index), "$id/$start", onOpen)
        val quote = remember(context) { context.toChatLinkContext() }
        Column(Modifier.padding(vertical = Tokens.Space.xxs)) { ChatContextCard(quote) }
        start = index + 1
    }
    if (start == 0) MessageContextGroup(contexts, id, onOpen)
    else if (start < contexts.size) MessageContextGroup(contexts.subList(start, contexts.size), "$id/$start", onOpen)
}
