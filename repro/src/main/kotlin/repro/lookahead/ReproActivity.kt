@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package repro.lookahead

import android.os.Bundle
import android.util.Log
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private var headerPrefix = "art"

private val LocalShared = staticCompositionLocalOf<SharedTransitionScope?> { null }

class ReproActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val own = intent.getStringExtra("mode") == "own"
        val seed = intent.getIntExtra("seed", 1)
        val variant = intent.getStringExtra("variant") ?: "match"
        headerPrefix = if (variant.startsWith("nomatch")) "header" else "art"
        val nestedLookahead = variant.endsWith("lookahead")
        setContent { Root(own, seed, nestedLookahead) }
    }
}

// Same shape as NavSharedTransitionLayout in the app: reuse a parent scope when there is one.
@Composable
private fun SharedLayout(content: @Composable () -> Unit) {
    if (LocalShared.current != null) {
        Box(Modifier.fillMaxSize()) { content() }
        return
    }
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalShared provides this) {
            Box(Modifier.fillMaxSize()) { content() }
        }
    }
}

// Same shape as QweBackdropSource: the pages live in their own ComposeView.
@Composable
private fun NestedSource(content: @Composable () -> Unit) {
    val parent = rememberCompositionContext()
    val latest by rememberUpdatedState(content)
    val layer = rememberGraphicsLayer()
    Box(
        Modifier.fillMaxSize().drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                FrameLayout(context).apply {
                    addView(
                        ComposeView(context).apply {
                            setParentCompositionContext(parent)
                            setContent { latest() }
                        },
                    )
                }
            },
        )
    }
}

@Composable
private fun Root(
    own: Boolean,
    seed: Int,
    nestedLookahead: Boolean,
) {
    SharedLayout {
        NestedSource {
            val pages =
                @Composable {
                    if (own) {
                        CompositionLocalProvider(LocalShared provides null) { Pages(seed) }
                    } else {
                        Pages(seed)
                    }
                }
            if (nestedLookahead) {
                LookaheadScope { Box(Modifier.fillMaxSize()) { pages() } }
            } else {
                pages()
            }
        }
    }
}

@Composable
private fun Pages(seed: Int) {
    val backStack = remember { mutableStateListOf(-1) }
    val random = remember { Random(seed) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        var steps = 0
        while (true) {
            delay(random.nextLong(16, 450))
            if (random.nextInt(3) == 0) launch { listState.animateScrollBy(random.nextInt(-900, 1200).toFloat()) }
            if (backStack.size == 1) {
                val visible = listState.layoutInfo.visibleItemsInfo
                if (visible.isNotEmpty()) backStack.add(visible[random.nextInt(visible.size)].index)
            } else if (random.nextInt(4) == 0 && backStack.size < 4) {
                backStack.add(random.nextInt(60))
            } else {
                backStack.removeAt(backStack.lastIndex)
            }
            if (++steps % 50 == 0) Log.i("Repro", "steps=$steps")
        }
    }
    SharedLayout {
        NavDisplay(
            backStack = backStack,
            onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
            transitionSpec = { (scaleIn(initialScale = 0.9f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.9f) + fadeOut()) },
            popTransitionSpec = { (scaleIn(initialScale = 0.9f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.9f) + fadeOut()) },
            entryProvider = { key -> NavEntry(key) { page -> Page(page, listState) } },
        )
    }
}

@Composable
private fun Page(
    page: Int,
    listState: androidx.compose.foundation.lazy.LazyListState,
) {
    val scope = LocalShared.current!!
    val visibility = LocalNavAnimatedContentScope.current
    with(scope) {
        if (page < 0) {
            LazyColumn(Modifier.fillMaxSize().background(Color.Black), state = listState) {
                items(60) { index ->
                    Row(Modifier.fillMaxWidth().padding(8.dp)) {
                        Box(
                            Modifier
                                .sharedElement(rememberSharedContentState("art$index"), visibility)
                                .size(64.dp)
                                .background(Color.Red),
                        )
                        Text("Item $index", Modifier.padding(16.dp), color = Color.White)
                    }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().background(Color.DarkGray)) {
                item {
                    Column(Modifier.fillMaxWidth()) {
                        Box(
                            Modifier
                                .sharedElement(rememberSharedContentState("$headerPrefix$page"), visibility)
                                .size(280.dp)
                                .background(Color.Red),
                        )
                        Box(
                            Modifier
                                .sharedBounds(rememberSharedContentState("container:$page"), visibility)
                                .fillMaxWidth()
                                .height(120.dp)
                                .background(Color.Blue),
                        )
                    }
                }
                items(20) { Text("Row $it", Modifier.padding(16.dp), color = Color.White) }
            }
        }
    }
}
