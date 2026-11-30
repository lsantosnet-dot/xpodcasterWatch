package com.xpodcaster.xpodcaster.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyColumnDefaults
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.xpodcaster.xpodcaster.R
import com.xpodcaster.xpodcaster.WatchApp
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Uma notícia para ler. [onNext] abre a seguinte (null na última). Com [passOnExit] (a notícia
 * foi aberta pelo "Próxima"), sair da tela conta como "já passei por esta": a próxima
 * notificação traz a notícia seguinte, não esta.
 */
@Composable
fun DetailScreen(
    app: WatchApp,
    index: Int,
    startParagraph: Int = 0,
    passOnExit: Boolean = false,
    onListen: () -> Unit,
    onNext: (() -> Unit)?,
) {
    val items by app.store.items.collectAsStateWithLifecycle()
    val item = items.getOrNull(index)
    // Um parágrafo por item da lista: rola melhor que um Text gigante.
    val paragraphs = item?.text.orEmpty().split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    val firstParagraphItem = 2 // depois do cabeçalho e do título
    val listState = rememberScalingLazyListState(
        initialCenterItemIndex = if (startParagraph > 0) firstParagraphItem + startParagraph else 0,
    )

    // Guarda o parágrafo do centro da tela como "última leitura"; chegar ao fim conta como lida.
    LaunchedEffect(item?.id) {
        val id = item?.id ?: return@LaunchedEffect
        snapshotFlow { listState.centerItemIndex }
            .distinctUntilChanged()
            .collect { center ->
                val paragraph = (center - firstParagraphItem).coerceIn(0, (paragraphs.size - 1).coerceAtLeast(0))
                val finished = center >= firstParagraphItem + paragraphs.size
                app.resume.saveReading(id, paragraph, finished)
            }
    }
    // Ouvir ou pular para a próxima já movem o marcador; só a saída "de verdade" marca como passada.
    val leavingByAction = remember(item?.id) { booleanArrayOf(false) }
    val markPassed by rememberUpdatedState {
        val current = item
        if (passOnExit && current != null && !leavingByAction[0]) {
            app.resume.saveReading(current.id, (paragraphs.size - 1).coerceAtLeast(0), finished = true)
        }
    }
    // Saiu do app (botão, palma da mão, tela apagou) ou voltou para a lista.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { markPassed() }
    DisposableEffect(item?.id) { onDispose { markPassed() } }

    // Texto longo: sem o efeito de encolher nas bordas, que atrapalha a leitura.
    val noScaling = ScalingLazyColumnDefaults.scalingParams(edgeScale = 1f, edgeAlpha = 1f)

    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
    ) {
        ScalingLazyColumn(
            state = listState,
            scalingParams = noScaling,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (item == null) {
                item { Text("Notícia não encontrada.", color = Muted) }
                return@ScalingLazyColumn
            }
            item {
                Text(
                    listOfNotNull("Perplexity", item.dateLabel).joinToString(" · "),
                    fontSize = 10.sp,
                    color = Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
            }
            item {
                Text(
                    item.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                )
            }
            paragraphs.forEach { p ->
                item {
                    Text(
                        p,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = Body,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    )
                }
            }
            item {
                Chip(
                    onClick = {
                        leavingByAction[0] = true
                        onListen()
                    },
                    label = { Text("Ouvir a partir daqui") },
                    icon = { Icon(painterResource(R.drawable.ic_play), null, Modifier.size(ChipDefaults.IconSize)) },
                    colors = ChipDefaults.primaryChipColors(),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            val next = items.getOrNull(index + 1)
            if (onNext != null && next != null) {
                item {
                    Chip(
                        onClick = {
                            leavingByAction[0] = true
                            onNext()
                        },
                        label = { Text("Próxima notícia") },
                        secondaryLabel = { Text(next.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(painterResource(R.drawable.ic_next), null, Modifier.size(ChipDefaults.IconSize)) },
                        colors = ChipDefaults.secondaryChipColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                Text("${index + 1} de ${items.size}", fontSize = 11.sp, color = Muted)
            }
        }
    }
}
