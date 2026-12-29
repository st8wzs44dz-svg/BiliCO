package erl.bilico.feature.comment

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.BottomFloatingAccessoryNavigationBarDefaults
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarDefaults
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import erl.bilico.data.model.Comment
import erl.bilico.data.model.CommentSort
import erl.bilico.data.model.DynamicImage
import erl.bilico.di.AppContainer
import erl.bilico.feature.dynamic.DynamicImageViewer
import erl.bilico.feature.video.LocalDetailBottomShiftPx
import erl.bilico.ui.LocalImageOriginRowKey
import erl.bilico.ui.LocalImageOriginScope
import erl.bilico.ui.LocalTopBarBounds
import erl.bilico.ui.PinnedBarDensity
import erl.bilico.ui.TopBarBounds
import erl.bilico.ui.components.CircularFloatingActionButton
import erl.bilico.ui.components.EmptyState
import erl.bilico.ui.components.ErrorState
import erl.bilico.ui.components.SkeletonRevealContainer
import erl.bilico.ui.components.compactNavBarBottomPadding
import erl.bilico.ui.components.navBottomPadding
import erl.bilico.ui.rememberImageOriginScope
import erl.bilico.ui.reportBottomBarTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CircularProgressIndicator
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Send
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.flow.distinctUntilChanged

private sealed interface ComposeTarget {
    data object Main : ComposeTarget
    data class Reply(val root: Comment) : ComposeTarget
}

@Composable
internal fun rememberCommentViewModel(
    container: AppContainer,
    oid: Long,
    type: Int = 1,
    targetRootId: Long = 0L,
    targetReplyId: Long = 0L,
    upMid: Long = 0L,
    targetMatchAuthor: String = "",
    targetMatchText: String = "",
    targetMatchMid: Long = 0L,
): CommentViewModel = viewModel(
    key = "comment-$type-$oid-$targetRootId-$targetReplyId-$targetMatchMid-${targetMatchAuthor.hashCode()}-${targetMatchText.hashCode()}",
) {
    CommentViewModel(
        container.comments, oid, type, targetRootId, targetReplyId,
        upMid = upMid,
        targetMatchAuthor = targetMatchAuthor,
        targetMatchText = targetMatchText,
        targetMatchMid = targetMatchMid,
    )
}

@Composable
fun CommentTab(
    container: AppContainer,
    oid: Long,
    onOpenUser: (Long) -> Unit,
    modifier: Modifier = Modifier,
    type: Int = 1,
    upMid: Long = 0L,
    listState: LazyListState = rememberLazyListState(),
    topInset: Dp = 0.dp,
    topGap: Dp = 12.dp,
    bottomInset: Dp = navBottomPadding(),
    targetRootId: Long = 0L,
    targetReplyId: Long = 0L,
    targetMatchAuthor: String = "",
    targetMatchText: String = "",
    targetMatchMid: Long = 0L,
    replyThreadController: ReplyThreadController? = null,
    showFab: Boolean = true,
    composeTrigger: Int = 0,
    toolbarViewModel: CommentViewModel? = null,
    sortInToolbar: Boolean = false,
    panelColor: Color? = null,
) {
    BindScrollToTop(listState)
    val viewModel = toolbarViewModel ?: rememberCommentViewModel(
        container = container,
        oid = oid,
        type = type,
        targetRootId = targetRootId,
        targetReplyId = targetReplyId,
        upMid = upMid,
        targetMatchAuthor = targetMatchAuthor,
        targetMatchText = targetMatchText,
        targetMatchMid = targetMatchMid,
    )
    val headerItems = if (sortInToolbar) 0 else 1
    val state by viewModel.state.collectAsStateWithLifecycle()
    val account by container.session.account.collectAsStateWithLifecycle()
    val blocks by container.blocks.snapshot.collectAsStateWithLifecycle()
    val visibleComments = remember(state.items, blocks) {
        state.items.mapNotNull { blocks.filterCommentTree(it) }
    }
    val sortTransition = rememberSortFadeTransition(
        renderedSort = state.renderedSort,
        items = visibleComments,
        resetKey = "$type-$oid",
    )
    val currentMid = account?.mid ?: container.session.mid()
    val flat = type == 1 // 视频和番剧评论共用的类型。
    val localThreadController = remember { ReplyThreadController() }
    val threadController = replyThreadController ?: localThreadController
    var composeTarget by remember { mutableStateOf<ComposeTarget?>(null) }
    var imageViewer by remember { mutableStateOf<Pair<List<DynamicImage>, Int>?>(null) }
    var highlightedCommentId by remember(type, oid) { mutableLongStateOf(0L) }
    val highlightStrength = rememberCommentFocusHighlight(highlightedCommentId) { highlightedCommentId = 0L }

    LaunchedEffect(viewModel, threadController) {
        threadController.onSubReplyAdded = viewModel::onSubReplyAdded
        threadController.onSubReplyDeleted = viewModel::onSubReplyDeleted
        threadController.onRootDeleted = viewModel::removeCommentLocally
    }

    LaunchedEffect(state.items, threadController) {
        threadController.itemsSnapshot = state.items
    }

    LaunchedEffect(state.focusRootId, sortTransition.currentItems, headerItems) {
        val focusId = state.focusRootId
        if (focusId > 0L && sortTransition.currentItems.isNotEmpty()) {
            val idx = sortTransition.currentItems.indexOfFirst { it.id == focusId }
            if (idx >= 0) {
                highlightedCommentId = focusId
                withFrameNanos { }
                listState.animateScrollToItem(idx + headerItems)
                viewModel.consumeFocusTarget()
            }
        }
    }

    LaunchedEffect(state.pendingReplyDialog) {
        val pending = state.pendingReplyDialog ?: return@LaunchedEffect
        threadController.open(pending.root, pending.targetReplyId, pending.targetReply)
        viewModel.consumeReplyDialog()
    }

    LaunchedEffect(listState, viewModel, headerItems) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .distinctUntilChanged()
            .collect { lastVisible ->
                val size = viewModel.state.value.items.size
                if (lastVisible != null && size > 0 && lastVisible >= size + headerItems - 3) {
                    viewModel.loadMore()
                }
            }
    }

    val inheritedBarBounds = LocalTopBarBounds.current
    val fallbackBarBounds = remember { TopBarBounds() }
    val activeBarBounds = inheritedBarBounds ?: fallbackBarBounds
    val imageOriginScope = rememberImageOriginScope(listState, activeBarBounds)

    androidx.compose.runtime.CompositionLocalProvider(
        LocalCommentTarget provides (oid to type),
        LocalImageOriginScope provides imageOriginScope,
    ) {
    Box(modifier) {
    Column(Modifier.fillMaxSize()) {
        val listPadding = PaddingValues(
            start = 12.dp,
            top = topGap + topInset,
            end = 12.dp,
            bottom = 88.dp + bottomInset,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (flat) {
                val color = panelColor ?: COUITheme.colorScheme.surfaceContainer
                val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                val fadeHeight = topInset.coerceIn(0.dp, 24.dp)
                val panel = Modifier.matchParentSize().padding(top = topInset - fadeHeight)
                if (fadeHeight > 0.dp) {
                    // Start the panel behind the glass bar so its gradient reaches into the sampled backdrop.
                    val fadeEnd = with(LocalDensity.current) { fadeHeight.toPx() }
                    val brush = remember(color, fadeEnd) {
                        Brush.verticalGradient(listOf(color.copy(alpha = 0f), color), endY = fadeEnd)
                    }
                    Box(panel.background(brush, shape))
                } else {
                    Box(panel.background(color, shape))
                }
            }
            SkeletonRevealContainer(
                showSkeleton = state.isLoading && sortTransition.currentItems.isEmpty(),
                resetKey = "$type-$oid",
                modifier = Modifier.fillMaxSize(),
                skeleton = {
                    CommentSkeletonList(
                        topInset = topInset,
                        topGap = if (sortInToolbar) 8.dp else topGap,
                        bottomInset = bottomInset,
                    )
                },
            ) {
                when {
                    sortTransition.currentItems.isEmpty() -> if (state.error != null) {
                        ErrorState(
                            message = state.error.orEmpty(),
                            modifier = Modifier.fillMaxSize().padding(top = topInset),
                            onRetry = viewModel::refresh,
                        )
                    } else {
                        EmptyState("还没有评论", Modifier.fillMaxSize().padding(top = topInset))
                    }

                    else -> {
                        val effectiveListPadding = PaddingValues(
                            start = if (flat) 20.dp else 12.dp,
                            top = topInset + if (sortInToolbar) 8.dp else topGap,
                            end = if (flat) 20.dp else 12.dp,
                            bottom = 88.dp + bottomInset,
                        )
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().scrollEndHaptic(),
                            contentPadding = effectiveListPadding,
                        ) {
                            if (!sortInToolbar) {
                                item(key = "header") {
                                    if (flat) {
                                        VideoCommentSortChips(state.sort, viewModel::selectSort)
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (state.sort == CommentSort.New) "最新评论" else "最热评论",
                                                style = COUITheme.textStyles.body1,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            )
                                            CommentSortTabRow(
                                                sort = state.sort,
                                                onSelectSort = viewModel::selectSort,
                                            )
                                        }
                                    }
                                }
                            }
                            val currentItems = sortTransition.currentItems
                            itemsIndexed(
                                currentItems,
                                key = { _, comment -> comment.id },
                                contentType = { _, _ -> "comment" },
                            ) { index, comment ->
                                CompositionLocalProvider(LocalImageOriginRowKey provides comment.id) {
                                    val commentRow: @Composable () -> Unit = {
                                        BiliCommentItem(
                                            comment = comment,
                                            onLike = {
                                                if (!container.session.isLoggedIn()) {
                                                    viewModel.showMessage("请先登录")
                                                } else {
                                                    viewModel.toggleLike(comment)
                                                }
                                            },
                                            onDislike = {
                                                if (!container.session.isLoggedIn()) {
                                                    viewModel.showMessage("请先登录")
                                                } else {
                                                    viewModel.toggleDislike(comment)
                                                }
                                            },
                                            onReply = {
                                                if (!container.session.isLoggedIn()) {
                                                    viewModel.showMessage("请先登录")
                                                } else {
                                                    composeTarget = ComposeTarget.Reply(comment)
                                                }
                                            },
                                            onOpenReplies = {
                                                threadController.open(it)
                                            },
                                            onOpenSubReply = { root, sub ->
                                                threadController.open(root, sub.id, sub)
                                            },
                                            onOpenUser = onOpenUser,
                                            onOpenImage = { imgs, idx -> imageViewer = imgs to idx },
                                            currentMid = currentMid,
                                            onDelete = { viewModel.deleteComment(comment) },
                                            onClick = { threadController.open(comment) },
                                            flat = flat,
                                            showDivider = flat && index < currentItems.lastIndex,
                                        )
                                    }
                                    if (flat) {
                                        val flatHighlight = if (comment.id == highlightedCommentId && highlightStrength > 0.005f) {
                                            val base = panelColor ?: COUITheme.colorScheme.surfaceContainer
                                            lerp(base, COUITheme.colorScheme.primary, 0.14f * highlightStrength.coerceIn(0f, 1f))
                                        } else {
                                            Color.Transparent
                                        }
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(top = if (sortInToolbar) 8.dp else 12.dp)
                                                .graphicsLayer { alpha = sortTransition.itemAlpha() }
                                                .clip(SquircleShape(10.dp))
                                                .background(flatHighlight),
                                        ) { commentRow() }
                                    } else {
                                        // 灰底页面 → 白卡片 → 浅灰楼中楼，三层配色照微博评论那套来。
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 10.dp)
                                                .graphicsLayer { alpha = sortTransition.itemAlpha() },
                                            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                            colors = commentFocusCardColors(
                                                highlighted = comment.id == highlightedCommentId,
                                                highlightStrength = highlightStrength,
                                            ),
                                            onClick = { threadController.open(comment) },
                                        ) { commentRow() }
                                    }
                                }
                            }
                            when {
                                state.isLoadingMore -> item(key = "more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            size = 18.dp,
                                        )
                                    }
                                }

                                state.isEnd -> item(key = "end") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .graphicsLayer { alpha = sortTransition.itemAlpha() },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "没有更多评论了",
                                            style = COUITheme.textStyles.footnote2,
                                            color = COUITheme.colorScheme.onSurfaceSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            state.message?.let { toast ->
                Text(
                    text = toast,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp + bottomInset)
                        .clip(SquircleShape(8.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    style = COUITheme.textStyles.footnote1,
                    color = Color.White,
                )
            }

            if (showFab) {
            // 评论入口改成右下角悬浮球：按下缩一圈，松手带一点回弹。
            val ballInteraction = remember { MutableInteractionSource() }
            val ballPressed by ballInteraction.collectIsPressedAsState()
            val ballScale = remember { Animatable(1f) }
            LaunchedEffect(ballPressed) {
                ballScale.animateTo(
                    targetValue = if (ballPressed) 0.94f else 1f,
                    animationSpec = if (ballPressed) {
                        spring(dampingRatio = 0.55f, stiffness = 1400f)
                    } else {
                        spring(dampingRatio = 0.34f, stiffness = 420f)
                    },
                )
            }
            val detailBottomShiftPx = LocalDetailBottomShiftPx.current
            val fabBottomInset = minOf(bottomInset, compactNavBarBottomPadding())
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = -detailBottomShiftPx() }
                    .padding(bottom = fabBottomInset),
            ) {
                PinnedBarDensity {
                    Box(Modifier.fillMaxSize()) {
                        CircularFloatingActionButton(
                            onClick = {
                                if (!container.session.isLoggedIn()) {
                                    viewModel.showMessage("请先登录")
                                } else {
                                    composeTarget = ComposeTarget.Main
                                }
                            },
                            interactionSource = ballInteraction,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .reportBottomBarTop(activeBarBounds)
                                .padding(
                                    end = BottomFloatingAccessoryNavigationBarDefaults.PaddingHorizontal,
                                    bottom = (BottomFloatingNavigationBarDefaults.MinHeightWithoutPaddingVertical -
                                        BottomFloatingAccessoryNavigationBarDefaults.AccessorySize) / 2,
                                )
                                .size(BottomFloatingAccessoryNavigationBarDefaults.AccessorySize)
                                .graphicsLayer {
                                    scaleX = ballScale.value
                                    scaleY = ballScale.value
                                },
                        ) {
                            Icon(
                                imageVector = COUIIcons.Send,
                                contentDescription = "发送评论",
                                modifier = Modifier.size(24.dp),
                                tint = COUITheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
            }
            LaunchedEffect(composeTrigger) {
                if (composeTrigger > 0) {
                    if (!container.session.isLoggedIn()) {
                        viewModel.showMessage("请先登录")
                    } else {
                        composeTarget = ComposeTarget.Main
                    }
                }
            }
        }
    }

    when (val target = composeTarget) {
        ComposeTarget.Main -> CommentComposerSheet(
            container = container,
            hint = "发一条友善的评论",
            onSubmit = { text, pictures, atMids ->
                composeTarget = null
                viewModel.postComment(text, pictures, atMids)
            },
            onDismiss = { composeTarget = null },
        )

        is ComposeTarget.Reply -> CommentComposerSheet(
            container = container,
            hint = "回复 @${target.root.userName}",
            onSubmit = { text, pictures, atMids ->
                composeTarget = null
                viewModel.postReply(target.root, text, pictures, atMids)
            },
            onDismiss = { composeTarget = null },
        )

        null -> Unit
    }

    if (replyThreadController == null) {
        ReplyDetailOverlay(
            controller = localThreadController,
            container = container,
            oid = oid,
            type = type,
            upMid = upMid,
            latestItems = state.items,
            topInset = topInset,
            bottomInset = bottomInset,
            onOpenUser = onOpenUser,
            modifier = Modifier.fillMaxSize(),
        )
    }

    imageViewer?.let { (images, index) ->
        DynamicImageViewer(
            images = images,
            initialIndex = index,
            onDismiss = { imageViewer = null },
        )
    }
    }
    }
}

@Composable
private fun VideoCommentSortChips(sort: CommentSort, onSelectSort: (CommentSort) -> Unit) {
    Row(
        modifier = Modifier.selectableGroup().padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VideoCommentSortChip("最热", sort == CommentSort.Hot) { onSelectSort(CommentSort.Hot) }
        VideoCommentSortChip("最新", sort == CommentSort.New) { onSelectSort(CommentSort.New) }
    }
}

@Composable
private fun VideoCommentSortChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = COUITheme.colorScheme
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.primary.copy(alpha = 0.12f) else colors.surfaceContainerHigh)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (selected) colors.primary else colors.onSurface,
        )
    }
}
