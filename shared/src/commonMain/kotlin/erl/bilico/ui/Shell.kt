package erl.bilico.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import erl.bilico.platform.LocalPlatformContext
import erl.bilico.platform.uptimeMillis
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import erl.bilico.data.settings.HomeTabType
import erl.bilico.data.settings.HomeTopBarShortcut
import erl.bilico.data.settings.MessageBadgeMode
import erl.bilico.data.settings.totalFor
import erl.bilico.di.AppContainer
import erl.bilico.feature.dynamic.DynamicFilters
import erl.bilico.feature.dynamic.DynamicPublishOverlay
import erl.bilico.feature.dynamic.DynamicScreen
import erl.bilico.feature.dynamic.DynamicScrollStates
import erl.bilico.feature.dynamic.rememberDynamicScrollStates
import erl.bilico.feature.feed.FeedScreen
import erl.bilico.feature.feed.FeedScrollStates
import erl.bilico.feature.feed.rememberFeedScrollStates
import erl.bilico.feature.me.MeScreen
import erl.bilico.feature.me.ProfileEditHost
import erl.bilico.feature.rank.RANKING_SECTIONS
import erl.bilico.feature.search.HomeSearchOverlay
import erl.bilico.feature.search.SearchSortMenuHost
import erl.bilico.feature.search.SearchViewModel
import erl.bilico.feature.search.showingResults
import erl.bilico.platform.LocalPlatformContext
import erl.bilico.platform.PlatformBackHandler
import erl.bilico.platform.showToast
import erl.bilico.player.PlaybackBridge
import io.github.suqi8.coui.kmp.anim.COUIInEase
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.anim.COUIOutEase
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.LocalPlatformBottomBarMaterialEnabled
import io.github.suqi8.coui.kmp.basic.LocalTransitionFastGlass
import io.github.suqi8.coui.kmp.basic.ProvideAppBarMaterialRecorder
import io.github.suqi8.coui.kmp.basic.rememberSearchResultsTransitionState
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayeredBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Settings
import erl.bilico.ui.components.MenuEditIcon
import erl.bilico.ui.components.NavDynamicFilledIcon
import erl.bilico.ui.components.NavDynamicOutlineIcon
import erl.bilico.ui.components.NavHomeFilledIcon
import erl.bilico.ui.components.NavHomeOutlineIcon
import erl.bilico.ui.components.NavMeFilledIcon
import erl.bilico.ui.components.NavMeOutlineIcon
import kotlin.math.abs
import kotlin.math.ceil

/** 底栏切页的交叉淡入时长。 */
internal const val MainTabFadeMillis = 220

/** 顶栏分段胶囊点击切页与番剧深浅色外壳过渡的同步时长。 */
internal const val SegmentSwitchMillis = 360

/** 搜索整屏面板淡入淡出时长（与 Cobo COUI `SearchPanelFadeMillis` 一致）。 */
private const val SearchPanelFadeMillis = 220

/** 顶栏标题行高度；与 [TopAppBarDefaults.CollapsedHeight]（52dp）对齐。 */
internal val TitleRowHeight = TopAppBarDefaults.CollapsedHeight

/** 底栏三格：推荐、动态、我的。直播收进推荐页顶部的分段胶囊里。 */
internal val tabTitles = listOf("推荐", "动态", "我的")

@Composable
fun MainShell(nav: NavState, container: AppContainer) {
    val tab = nav.mainTab
    val holder = rememberSaveableStateHolder()
    val backdrop = rememberLayerBackdrop()
    val mainBarLayer = rememberLayerBackdrop(upstream = backdrop)
    val mainBarBackdrop = rememberLayeredBackdrop(
        parent = backdrop,
        overlay = mainBarLayer,
    )
    val darkMainBarLayer = rememberLayerBackdrop(upstream = backdrop)
    val darkMainBarBackdrop = rememberLayeredBackdrop(
        parent = backdrop,
        overlay = darkMainBarLayer,
    )
    val searchBackdrop = rememberLayerBackdrop()
    val topBarBounds = remember { TopBarBounds() }
    var feedCollapse by remember { mutableFloatStateOf(0f) }
    var dynamicCollapse by remember { mutableFloatStateOf(0f) }
    var dynamicFilterIndex by rememberSaveable { mutableIntStateOf(0) }
    var feedRefreshTick by remember { mutableIntStateOf(0) }
    var feedPrimaryTapTick by remember { mutableIntStateOf(0) }
    var dynamicRefreshTick by remember { mutableIntStateOf(0) }
    val userDarkMode by container.settings.darkMode.collectAsStateWithLifecycle()

    val searchViewModel: SearchViewModel = viewModel { SearchViewModel(container.search) }
    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
    val searchHistory by container.settings.searchHistory.collectAsStateWithLifecycle()
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val panelProgress = remember { Animatable(0f) }
    val panelAlpha = remember { Animatable(0f) }
    val showingResults = searchState.showingResults()
    val panelMounted by remember {
        derivedStateOf {
            searchExpanded || panelProgress.value > 0.001f || panelAlpha.value > 0.001f
        }
    }
    val feedPanelCovering = tab == 0 && panelMounted
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val openFeedSearch: () -> Unit = {
        searchViewModel.reset()
        searchExpanded = true
    }
    val cancelFeedSearch: () -> Unit = {
        keyboard?.hide()
        focusManager.clearFocus()
        searchExpanded = false
    }
    val submitHomeSearch: (String) -> Unit = { raw ->
        val keyword = raw.trim()
        if (keyword.isNotEmpty()) {
            keyboard?.hide()
            focusManager.clearFocus()
            container.settings.addSearchHistory(keyword)
            searchViewModel.submit(keyword)
        }
    }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            searchViewModel.loadHot()
            panelProgress.snapTo(1f)
            panelAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = SearchPanelFadeMillis, easing = COUIInEase),
            )
        } else if (panelProgress.value > 0f || panelAlpha.value > 0f) {
            panelAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = SearchPanelFadeMillis, easing = COUIOutEase),
            )
            panelProgress.snapTo(0f)
            if (!searchExpanded) {
                searchViewModel.reset()
            }
        }
    }

    LaunchedEffect(tab) {
        if (tab != 0 && (searchExpanded || panelProgress.value > 0f || panelAlpha.value > 0f)) {
            keyboard?.hide()
            focusManager.clearFocus()
            searchExpanded = false
            panelProgress.snapTo(0f)
            panelAlpha.snapTo(0f)
            searchViewModel.reset()
        }
    }

    // 排序菜单只属于结果态：退回发现/建议页或清空提交词时收起，避免漂浮在没有锚点的位置。
    LaunchedEffect(showingResults) {
        if (!showingResults) sortMenuExpanded = false
    }

    val searchTransition = rememberSearchResultsTransitionState(
        showingResults = showingResults,
        loading = searchState.isLoading,
        queryKey = searchState.submitted,
    )

    val verticalRailActive = LocalVerticalRailActive.current
    val railController = LocalVerticalRailController.current
    val railCameraCenterY = LocalVerticalRailCameraCenterY.current
    val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val railHeaderTopPad = if (verticalRailActive) {
        if (railCameraCenterY != null) {
            (railCameraCenterY - statusBarTopDp - TitleRowHeight / 2f).coerceAtLeast(0.dp)
        } else {
            (12.dp - statusBarTopDp).coerceAtLeast(0.dp)
        }
    } else {
        0.dp
    }
    val topBarHeight = pinnedHeight(TitleRowHeight) + railHeaderTopPad
    val account by container.session.account.collectAsStateWithLifecycle()
    LaunchedEffect(account?.mid, tab) {
        if (account != null) container.messages.refreshUnread(force = false)
    }
    var dynamicComposerOpen by remember { mutableStateOf(false) }
    var editProfileOpen by remember { mutableStateOf(false) }
    val homeTabsLayout by container.settings.feed.homeTabs.collectAsStateWithLifecycle()
    val singleRowFeedTopBar by container.settings.feed.singleRowTopBar.collectAsStateWithLifecycle()
    val homeTopBarShortcuts by container.settings.feed.homeTopBarShortcuts.collectAsStateWithLifecycle()
    val rankingSectionStyle by container.settings.feed.rankingSectionStyle.collectAsStateWithLifecycle()
    val rankingSectionArrow by container.settings.feed.rankingSectionArrow.collectAsStateWithLifecycle()
    val rankingSectionRid by container.settings.feed.rankingSectionRid.collectAsStateWithLifecycle()
    val rankingSectionIndex = remember(rankingSectionRid) {
        RANKING_SECTIONS.indexOfFirst { it.rid == rankingSectionRid }.coerceAtLeast(0)
    }
    val onRankingSectionSelect: (Int) -> Unit = { idx ->
        RANKING_SECTIONS.getOrNull(idx)?.let { container.settings.feed.setRankingSectionRid(it.rid) }
    }
    val feedTabs = remember(homeTabsLayout) { homeTabsLayout.visibleTabs() }
    val feedTabLabels = remember(feedTabs) { feedTabs.map { it.label } }
    var segment by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(feedTabs.size) {
        if (segment >= feedTabs.size) segment = (feedTabs.size - 1).coerceAtLeast(0)
    }
    val feedPager = rememberPagerState(
        initialPage = segment.coerceIn(0, (feedTabs.size - 1).coerceAtLeast(0)),
        pageCount = { feedTabs.size },
    )
    val dynamicPager = rememberPagerState(initialPage = dynamicFilterIndex, pageCount = { DynamicFilters.size })
    val feedScrollStates = rememberFeedScrollStates()
    val dynamicScrollStates = rememberDynamicScrollStates()
    val meListState = rememberLazyListState()
    val searchListState = rememberLazyGridState()

    val pageDensity = LocalDensity.current
    val titleHeightPx = with(pageDensity) { TitleRowHeight.toPx() }
    val feedHasTwoRow = feedTabs.size > 1 && !singleRowFeedTopBar
    val currentTabHasTwoRow = (tab == 0 && feedHasTwoRow) || (tab == 1 && account != null)
    val feedCollapsedFraction: () -> Float = {
        if (searchExpanded || !feedHasTwoRow) 0f else (feedCollapse / titleHeightPx).coerceIn(0f, 1f)
    }
    val dynamicCollapsedFraction: () -> Float = {
        (dynamicCollapse / titleHeightPx).coerceIn(0f, 1f)
    }
    val collapseShown = remember { Animatable(0f) }
    var wasSearchExpanded by remember { mutableStateOf(searchExpanded) }
    var previousTab by remember { mutableIntStateOf(tab) }
    var previousTabHadTwoRow by remember { mutableStateOf(currentTabHasTwoRow) }
    LaunchedEffect(tab, searchExpanded, feedHasTwoRow, account != null, titleHeightPx) {
        val tabChanged = previousTab != tab
        val cameFromTwoRow = previousTabHadTwoRow
        previousTab = tab
        previousTabHadTwoRow = currentTabHasTwoRow
        val searchTransition = (wasSearchExpanded != searchExpanded) || (searchExpanded && collapseShown.value > 0f)
        wasSearchExpanded = searchExpanded
        var firstEmission = true
        snapshotFlow {
            if (!feedHasTwoRow) {
                (dynamicCollapse / titleHeightPx).coerceIn(0f, 1f)
            } else if (tab == 0 && searchExpanded) {
                0f
            } else {
                when (tab) {
                    0 -> (feedCollapse / titleHeightPx).coerceIn(0f, 1f)
                    1 -> (dynamicCollapse / titleHeightPx).coerceIn(0f, 1f)
                    else -> 0f
                }
            }
        }
            .distinctUntilChanged()
            .collectLatest { target ->
                val snapBetweenSingleAndTwoRow =
                    firstEmission && tabChanged && (!cameFromTwoRow || !currentTabHasTwoRow)
                val animate = !snapBetweenSingleAndTwoRow && (
                    (firstEmission && (tabChanged || searchTransition)) ||
                        abs(target - collapseShown.value) > 0.6f
                    )
                firstEmission = false
                if (animate) {
                    collapseShown.animateTo(target, tween(MainTabFadeMillis))
                } else {
                    collapseShown.snapTo(target)
                }
            }
    }
    val collapsed: () -> Float = { collapseShown.value }

    val onMainTab by remember(nav) {
        derivedStateOf { nav.stack.lastOrNull { !it.exiting }?.route == Route.Main }
    }
    // 首页带着融合球点开新视频时，进场这一秒里底栏不该先把融合球收起来再放回去：
    // 那三个弹簧会把整条底栏连同它背后的模糊层一起拖着重画。
    val rawOrbVisible = nav.minimizedEntry != null || nav.isMinimizingToOrb
    val enteringOverMain by remember(nav) {
        derivedStateOf {
            val topEntry = nav.stack.lastOrNull { !it.exiting }
            nav.stack.count { !it.exiting } == 2 && topEntry != null && topEntry.expand &&
                !topEntry.previewing && topEntry.progress.value < 1f
        }
    }
    var settledOrbVisible by remember { mutableStateOf(rawOrbVisible) }
    SideEffect { if (!enteringOverMain) settledOrbVisible = rawOrbVisible }

    val searchFullyCovered by remember {
        derivedStateOf {
            tab == 0 && searchExpanded && panelAlpha.value >= 0.999f && panelProgress.value >= 0.999f
        }
    }
    val searchPanelSettled by remember {
        derivedStateOf { panelAlpha.value >= 0.999f && panelProgress.value >= 0.999f }
    }

    val userIsDark = isDarkTheme(userDarkMode)
    val userPageBg = pageContainerColor()
    val bangumiTabIndex = remember(feedTabs) { feedTabs.indexOf(HomeTabType.BANGUMI) }
    val tabBangumiWeight = animateFloatAsState(
        targetValue = if (tab == FEED_TAB_INDEX && !feedPanelCovering && bangumiTabIndex >= 0) 1f else 0f,
        animationSpec = tween(MainTabFadeMillis),
        label = "bangumiTabWeight",
    )
    val shellScope = rememberCoroutineScope()
    var segmentTapDriven by remember { mutableStateOf(false) }
    var segmentTapCurrent by remember {
        mutableFloatStateOf(if (bangumiTabIndex >= 0 && segment == bangumiTabIndex) 1f else 0f)
    }
    val segmentTapProgress = remember {
        Animatable(if (bangumiTabIndex >= 0 && segment == bangumiTabIndex) 1f else 0f)
    }
    var segmentTapJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(bangumiTabIndex) {
        segmentTapJob?.cancel()
        segmentTapJob = null
        segmentTapDriven = false
        val snapped = if (bangumiTabIndex >= 0 && segment == bangumiTabIndex) 1f else 0f
        segmentTapCurrent = snapped
        segmentTapProgress.snapTo(snapped)
    }

    LaunchedEffect(feedPager) {
        feedPager.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                segmentTapJob?.cancel()
                segmentTapJob = null
                segmentTapDriven = false
            }
        }
    }

    // 滑动/惯性阶段直接由 visiblePagesInfo 的真实像素位移还原连续页位置，
    // 规避 PagerState 在 animateScrollToPage / 惯性松手瞬间先把 currentPage 跳到目标页并把 offsetFraction 夹在 ±0.5 导致的硬切；
    // 点击顶栏分段胶囊（尤其跨页切到番剧）则由独立的 segmentTapProgress 全程平滑过渡。
    val pagerBangumiProgress: () -> Float = {
        if (bangumiTabIndex < 0) {
            0f
        } else {
            val layoutInfo = feedPager.layoutInfo
            val pageSize = layoutInfo.pageSize
            val firstVisible = layoutInfo.visiblePagesInfo.firstOrNull()
            val pagePos = if (pageSize > 0 && firstVisible != null) {
                firstVisible.index - firstVisible.offset.toFloat() / pageSize.toFloat()
            } else {
                feedPager.currentPage + feedPager.currentPageOffsetFraction
            }
            (1f - abs(pagePos - bangumiTabIndex.toFloat())).coerceIn(0f, 1f)
        }
    }
    val rawBangumiProgress: () -> Float = {
        if (segmentTapDriven) segmentTapCurrent else pagerBangumiProgress()
    }
    val bangumiProgress: () -> Float = {
        rawBangumiProgress() * tabBangumiWeight.value
    }
    val onCapsuleSegment: (Int) -> Unit = { target ->
        if (target != segment || segmentTapDriven) {
            val startProgress = rawBangumiProgress()
            val targetProgress = if (bangumiTabIndex >= 0 && target == bangumiTabIndex) 1f else 0f
            segmentTapJob?.cancel()
            segmentTapCurrent = startProgress
            segmentTapDriven = true
            segment = target
            segmentTapJob = shellScope.launch {
                segmentTapProgress.snapTo(startProgress)
                if (abs(targetProgress - startProgress) > 0.001f) {
                    segmentTapProgress.animateTo(
                        targetValue = targetProgress,
                        animationSpec = tween(
                            durationMillis = SegmentSwitchMillis,
                            easing = FastOutSlowInEasing,
                        ),
                    ) {
                        segmentTapCurrent = value
                    }
                } else {
                    segmentTapCurrent = targetProgress
                }
                snapshotFlow { !feedPager.isScrollInProgress && feedPager.settledPage == target }
                    .first { it }
                segmentTapDriven = false
            }
        }
    }
    val baseChromeVisible = remember(feedPager, userIsDark, bangumiTabIndex) {
        derivedStateOf { userIsDark || bangumiProgress() < 0.999f }
    }
    val darkChromeVisible = remember(feedPager, userIsDark, bangumiTabIndex) {
        derivedStateOf { !userIsDark && bangumiProgress() > 0.001f }
    }
    // 状态栏图标反色等滑动与胶囊点击过渡停稳后再同步，避免动画最敏感帧触发 SystemUI Binder IPC 与全局重组。
    LaunchedEffect(nav, feedPager, tab, feedPanelCovering, bangumiTabIndex) {
        snapshotFlow {
            when {
                tab != FEED_TAB_INDEX || feedPanelCovering || bangumiTabIndex < 0 -> false
                feedPager.isScrollInProgress || segmentTapDriven -> null
                else -> feedPager.settledPage == bangumiTabIndex
            }
        }
            .distinctUntilChanged()
            .collect { darkBars ->
                if (darkBars != null) nav.mainForceDark = darkBars
            }
    }
    DisposableEffect(nav) {
        onDispose { nav.mainForceDark = false }
    }

    val baseChromeAlpha: () -> Float = { if (userIsDark) 1f else (1f - bangumiProgress()) }
    val darkChromeAlpha: () -> Float = bangumiProgress
    // 顶栏/底栏边界与融合球落点仅在分页停稳后切换上报方，拖动与胶囊过渡全程不触发 MainShell 重组。
    val settledBangumi = !userIsDark && tab == FEED_TAB_INDEX && bangumiTabIndex >= 0 &&
        segment == bangumiTabIndex && !segmentTapDriven && !feedPanelCovering
    val baseReportsBounds = !settledBangumi
    val darkReportsBounds = settledBangumi

    val context = LocalPlatformContext.current
    val freezeStaticForOrbMinimize =
        !erl.bilico.platform.platformUsesOffscreenExpandCompositing &&
            nav.stack.any { (it.exiting || it.previewing) && it.minimizingToOrb && it.belowFrozen } &&
            !feedPanelCovering
    val orbFreezeScale = (2.25f / pageDensity.density).coerceIn(0.67f, 1f)
    Box(Modifier.fillMaxSize()) {
        // Layer 1~3：首页内容 + 常态顶栏 + 悬浮底栏。整个搜索面板覆盖周期只冻结一次快照：
        // 完全遮盖后在外层跳过 blit，关闭首帧直接复用已缓存快照，避免收起首帧重复录制整屏。
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent { if (!searchFullyCovered) drawContent() },
        ) {
            ExitSnapshotHost(
                exiting = feedPanelCovering,
                hasSurfaceView = false,
                rasterizeScale = 1f,
            ) {
                Box(Modifier.fillMaxSize()) {
                    // Layer 1: 页面主内容。保持用户原有全局主题，底层用纯 GPU 影院暗幕无缝渐暗，消除横滑黑白硬切竖缝。
                    CompositionLocalProvider(LocalTopBarBounds provides topBarBounds) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {}
                                .layerBackdropIf(BlurEffectsEnabled, backdrop)
                                .background(userPageBg)
                                .then(if (feedPanelCovering) Modifier.clearAndSetSemantics {} else Modifier),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = bangumiProgress() }
                                    .background(BangumiCinemaBackground),
                            )
                            ExitSnapshotHost(
                                exiting = freezeStaticForOrbMinimize,
                                hasSurfaceView = false,
                                rasterizeScale = orbFreezeScale,
                            ) {
                                Crossfade(
                                    targetState = tab,
                                    animationSpec = tween(MainTabFadeMillis),
                                    modifier = Modifier.fillMaxSize(),
                                    label = "mainTabPage",
                                ) { page ->
                                    holder.SaveableStateProvider(page) {
                                        when (page) {
                                            0 -> FeedScreen(
                                                container = container,
                                                nav = nav,
                                                topInset = topBarHeight,
                                                tabs = feedTabs,
                                                segment = segment,
                                                onSegment = { segment = it },
                                                onCollapse = { feedCollapse = it },
                                                pagerState = feedPager,
                                                refreshTick = feedRefreshTick,
                                                primaryTapTick = feedPrimaryTapTick,
                                                scrollStates = feedScrollStates,
                                                rankingSectionIndex = rankingSectionIndex,
                                                onRankingSectionSelect = onRankingSectionSelect,
                                                rankingSectionStyle = rankingSectionStyle,
                                                singleRowTopBar = singleRowFeedTopBar,
                                            )

                                            1 -> DynamicScreen(
                                                container = container,
                                                nav = nav,
                                                topInset = topBarHeight,
                                                filterIndex = dynamicFilterIndex,
                                                onFilterSelect = { dynamicFilterIndex = it },
                                                pagerState = dynamicPager,
                                                onCollapse = { dynamicCollapse = it },
                                                refreshTick = dynamicRefreshTick,
                                                scrollStates = dynamicScrollStates,
                                                isTabActive = tab == 1,
                                            )

                                            else -> MeScreen(
                                                container = container,
                                                nav = nav,
                                                topInset = topBarHeight,
                                                listState = meListState,
                                                onEditProfile = {
                                                    if (account == null) showToast(context, "登录后可用")
                                                    else editProfileOpen = true
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Layer 2: 顶栏模糊材质层 + 分段胶囊行（浅/深两套常驻热挂载，不可见时跳过 place 零 GPU 与零触摸开销）
                    val renderUnderlay: @Composable (Color, LayerBackdrop, State<Boolean>, () -> Float, Boolean) -> Unit =
                        { containerColor, barLayer, visibleState, alphaProvider, reportBounds ->
                            ExitSnapshotHost(
                                exiting = freezeStaticForOrbMinimize,
                                hasSurfaceView = false,
                                rasterizeScale = orbFreezeScale,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .chromeLayerVisibility(visible = visibleState, alphaProvider = alphaProvider)
                                    .then(if (reportBounds) Modifier else Modifier.clearAndSetSemantics {}),
                            ) {
                                CompositionLocalProvider(
                                    LocalBackdrop provides if (BlurEffectsEnabled) backdrop else null,
                                    LocalEdgeToEdge provides true,
                                ) {
                                    PinnedBarDensity {
                                        ProvideAppBarMaterialRecorder(
                                            if (BlurEffectsEnabled && !platformUseVeiledAppBarBackdrop) barLayer else null,
                                        ) {
                                            MainBarUnderlay(
                                                tab = tab,
                                                loggedIn = account != null,
                                                collapsed = collapsed,
                                                feedTabs = feedTabs,
                                                feedTabLabels = feedTabLabels,
                                                feedPager = feedPager,
                                                feedScrollStates = feedScrollStates,
                                                onSegment = onCapsuleSegment,
                                                dynamicPager = dynamicPager,
                                                dynamicScrollStates = dynamicScrollStates,
                                                meListState = meListState,
                                                onDynamicFilter = { dynamicFilterIndex = it },
                                                onFeedReselect = { feedRefreshTick++ },
                                                onDynamicReselect = { dynamicRefreshTick++ },
                                                onDoubleTap = {
                                                    when (tab) {
                                                        0 -> feedRefreshTick++
                                                        1 -> dynamicRefreshTick++
                                                    }
                                                },
                                                searchExpanded = searchExpanded,
                                                panelCovering = feedPanelCovering,
                                                bounds = topBarBounds,
                                                feedSelectedSegment = if (segmentTapDriven) segment else feedPager.targetPage,
                                                reportBounds = reportBounds,
                                                containerColor = containerColor,
                                                scrollDensity = pageDensity,
                                                rankingSectionIndex = rankingSectionIndex,
                                                onRankingSectionSelect = onRankingSectionSelect,
                                                rankingSectionStyle = rankingSectionStyle,
                                                rankingSectionArrow = rankingSectionArrow,
                                                singleRowFeedTopBar = singleRowFeedTopBar,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .graphicsLayer {},
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    renderUnderlay(userPageBg, mainBarLayer, baseChromeVisible, baseChromeAlpha, baseReportsBounds)
                    if (!userIsDark) {
                        BiliCoTheme(darkMode = 2) {
                            renderUnderlay(
                                BangumiCinemaBackground,
                                darkMainBarLayer,
                                darkChromeVisible,
                                darkChromeAlpha,
                                darkReportsBounds,
                            )
                        }
                    }

                    // Layer 3: 悬浮底部导航栏（同样热挂载 + placement 隐藏，消除切入切出首帧冷组合掉帧；垂直栏模式下迁入侧边系统栏）
                    if (!verticalRailActive || railController == null) {
                        val renderBottomBar: @Composable (State<Boolean>, () -> Float, Boolean) -> Unit =
                            { visibleState, alphaProvider, reportBounds ->
                                CompositionLocalProvider(
                                    LocalBackdrop provides if (BlurEffectsEnabled) backdrop else null,
                                    LocalPlatformBottomBarMaterialEnabled provides false,
                                ) {
                                    PinnedBarDensity {
                                        FloatingBottomBar(
                                            tab = tab,
                                            onTab = { target -> if (!feedPanelCovering) nav.setTab(target) },
                                            onReselect = { index ->
                                                if (!feedPanelCovering) {
                                                    when (index) {
                                                        0 -> feedRefreshTick++
                                                        1 -> dynamicRefreshTick++
                                                    }
                                                }
                                            },
                                            onPrimaryReselect = {
                                                if (!feedPanelCovering) feedPrimaryTapTick++
                                            },
                                            barBounds = if (!feedPanelCovering && reportBounds) topBarBounds else null,
                                            orbVisible = if (enteringOverMain) settledOrbVisible else rawOrbVisible,
                                            leftOrbVisible = tab == DYNAMIC_TAB_INDEX,
                                            onLeftOrbClick = {
                                                if (!feedPanelCovering) {
                                                    if (account == null) nav.push(Route.Login) else dynamicComposerOpen = true
                                                }
                                            },
                                            orbOrigin = if (reportBounds) nav.orbOrigin else null,
                                            orbArtworkUrl = PlaybackBridge.currentArtworkUrl,
                                            orbIsPlaying = PlaybackBridge.currentIsPlaying && (onMainTab || nav.isMinimizingToOrb),
                                            onOrbClick = { if (!feedPanelCovering) nav.restoreMinimized() },
                                            onOrbTogglePlay = { PlaybackBridge.togglePlayPause(context) },
                                            onOrbStop = { nav.dismissMinimized(pausePlayback = true) },
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .chromeLayerVisibility(visible = visibleState, alphaProvider = alphaProvider)
                                                .then(
                                                    if (feedPanelCovering || !reportBounds) {
                                                        Modifier.clearAndSetSemantics {}
                                                    } else {
                                                        Modifier
                                                    },
                                                ),
                                        )
                                    }
                                }
                            }
                        renderBottomBar(baseChromeVisible, baseChromeAlpha, baseReportsBounds)
                        if (!userIsDark) {
                            BiliCoTheme(darkMode = 2) {
                                renderBottomBar(darkChromeVisible, darkChromeAlpha, darkReportsBounds)
                            }
                        }
                    } else if (onMainTab) {
                        val unreadState by container.messages.unread.collectAsStateWithLifecycle()
                        val messageBadgeMode by container.settings.messageBadgeMode.collectAsStateWithLifecycle()
                        val messageUnreadTypes by container.settings.messageUnreadTypes.collectAsStateWithLifecycle()
                        val unreadCount = if (messageBadgeMode == MessageBadgeMode.HIDDEN) {
                            0
                        } else {
                            unreadState.totalFor(messageUnreadTypes)
                        }
                        val railOwnerKey = "main_shell"
                        val railOwnerToken = remember { Any() }
                        var railLastTapTab by remember { mutableIntStateOf(-1) }
                        var railLastTapTime by remember { mutableLongStateOf(0L) }
                        val railTabClick: (Int) -> Unit = { index ->
                            if (!feedPanelCovering) {
                                val now = uptimeMillis()
                                when {
                                    index != tab -> {
                                        railLastTapTab = -1
                                        nav.setTab(index)
                                    }

                                    index == FEED_TAB_INDEX -> {
                                        railLastTapTab = -1
                                        feedPrimaryTapTick++
                                    }

                                    railLastTapTab == index && now - railLastTapTime < 300L -> {
                                        railLastTapTab = -1
                                        when (index) {
                                            0 -> feedRefreshTick++
                                            1 -> dynamicRefreshTick++
                                        }
                                    }

                                    else -> {
                                        railLastTapTab = index
                                        railLastTapTime = now
                                    }
                                }
                            }
                        }
                        val shortcutClick: (HomeTopBarShortcut) -> Unit = { shortcut ->
                            when (shortcut) {
                                HomeTopBarShortcut.AVATAR -> nav.setTab(ME_TAB_INDEX)
                                HomeTopBarShortcut.SEARCH -> openFeedSearch()
                                HomeTopBarShortcut.MESSAGES -> nav.push(Route.Messages)
                                HomeTopBarShortcut.HISTORY -> nav.push(Route.History)
                                HomeTopBarShortcut.FAVORITES -> nav.push(Route.Favorites)
                                HomeTopBarShortcut.WATCH_LATER -> nav.push(Route.WatchLater)
                                HomeTopBarShortcut.DOWNLOADS -> nav.push(Route.Downloads)
                                HomeTopBarShortcut.BANGUMI_FOLLOW -> nav.push(Route.BangumiFollow)
                                HomeTopBarShortcut.FOLLOWING -> nav.push(Route.Following)
                                HomeTopBarShortcut.SPACE -> account?.mid?.let { nav.push(Route.Space(it)) } ?: nav.push(Route.Login)
                                HomeTopBarShortcut.BLOCK_MANAGER -> nav.push(Route.BlockManager)
                                HomeTopBarShortcut.SETTINGS -> nav.push(Route.Settings)
                                HomeTopBarShortcut.REFRESH -> feedRefreshTick++
                            }
                        }
                        val railTopButtons = when (tab) {
                            0 -> if (searchExpanded) {
                                listOf(
                                    VerticalRailButton(
                                        icon = COUIIcons.Close,
                                        contentDescription = "关闭搜索",
                                        active = true,
                                        slotKey = "close_search",
                                        onClick = cancelFeedSearch,
                                    ),
                                )
                            } else {
                                homeTopBarShortcuts.right.map { shortcut ->
                                    VerticalRailButton(
                                        icon = shortcut.iconVector(),
                                        contentDescription = shortcut.label,
                                        badgeCount = if (shortcut == HomeTopBarShortcut.MESSAGES) unreadCount else 0,
                                        slotKey = "shortcut_${shortcut.id}",
                                        onClick = { shortcutClick(shortcut) },
                                    )
                                }
                            }

                            ME_TAB_INDEX -> if (account != null) {
                                listOf(
                                    VerticalRailButton(
                                        icon = MenuEditIcon,
                                        contentDescription = "编辑资料",
                                        slotKey = "edit_profile",
                                        onClick = { editProfileOpen = true },
                                    ),
                                )
                            } else {
                                emptyList()
                            }

                            else -> emptyList()
                        }
                        val railBottomButtons = buildList {
                            when (tab) {
                                DYNAMIC_TAB_INDEX -> add(
                                    VerticalRailButton(
                                        icon = COUIIcons.Add,
                                        contentDescription = "发动态",
                                        slotKey = "end",
                                        onClick = {
                                            if (!feedPanelCovering) {
                                                if (account == null) nav.push(Route.Login) else dynamicComposerOpen = true
                                            }
                                        },
                                    ),
                                )

                                ME_TAB_INDEX -> add(
                                    VerticalRailButton(
                                        icon = COUIIcons.Settings,
                                        contentDescription = "设置",
                                        slotKey = "end",
                                        onClick = { nav.push(Route.Settings) },
                                    ),
                                )
                            }
                        }
                        val railContent = VerticalRailContent(
                            ownerKey = railOwnerKey,
                            topButtons = railTopButtons,
                            navTabs = listOf(
                                VerticalRailButton(
                                    icon = NavHomeOutlineIcon,
                                    selectedIcon = NavHomeFilledIcon,
                                    contentDescription = "推荐",
                                    label = "推荐",
                                    active = tab == 0,
                                    onClick = { railTabClick(0) },
                                ),
                                VerticalRailButton(
                                    icon = NavDynamicOutlineIcon,
                                    selectedIcon = NavDynamicFilledIcon,
                                    contentDescription = "动态",
                                    label = "动态",
                                    active = tab == 1,
                                    onClick = { railTabClick(1) },
                                ),
                                VerticalRailButton(
                                    icon = NavMeOutlineIcon,
                                    selectedIcon = NavMeFilledIcon,
                                    contentDescription = "我的",
                                    label = "我的",
                                    active = tab == ME_TAB_INDEX,
                                    onClick = { railTabClick(ME_TAB_INDEX) },
                                ),
                            ),
                            bottomButtons = railBottomButtons,
                        )
                        SideEffect { railController.publish(railContent, railOwnerToken) }
                        DisposableEffect(railController, railOwnerKey, railOwnerToken) {
                            onDispose { railController.clear(railOwnerKey, railOwnerToken) }
                        }
                        LaunchedEffect(Unit) { topBarBounds.reportBottomBar(0f) }
                    }
                }
            }
        }

        // Layer 4: 首页搜索整屏面板（退场淡出时冻结快照，避免每帧重绘列表与裁切）
        if (feedPanelCovering) {
            ExitSnapshotHost(
                exiting = !searchExpanded,
                hasSurfaceView = false,
            ) {
                HomeSearchOverlay(
                    topBarHeight = topBarHeight,
                    searchBackdrop = searchBackdrop,
                    searchExpanded = searchExpanded,
                    panelProgress = { panelProgress.value },
                    panelAlpha = { panelAlpha.value },
                    state = searchState,
                    transitionState = searchTransition,
                    history = searchHistory,
                    viewModel = searchViewModel,
                    container = container,
                    nav = nav,
                    barBounds = topBarBounds,
                    onSelectKeyword = submitHomeSearch,
                    modifier = Modifier.fillMaxSize(),
                    listState = searchListState,
                )
            }
        }

        // Layer 4.5: 搜索面板之上的融合球。面板铺满整屏，会盖住底栏上的那颗，
        // 从搜索结果的视频返回时球就被面板吞掉。这里补一颗，面板收起后交还底栏那颗。
        if (!verticalRailActive && feedPanelCovering && (nav.minimizedEntry != null || nav.isMinimizingToOrb)) {
            nav.orbOrigin?.let { origin ->
                CompositionLocalProvider(
                    LocalBackdrop provides if (BlurEffectsEnabled) backdrop else null,
                ) {
                    SecondaryPlaybackOrbOverlay(nav = nav, orbOrigin = origin)
                }
            }
        }

        // Layer 5: 标题行与展开后的 TopAppBarSearchBar（在最顶层，确保搜索胶囊和“取消”按钮不被面板遮挡）
        // 搜索面板挂载期间稳定采样 searchBackdrop；常态下采样 Layer 2 单遍录制的顶栏成品层，
        // 让极简单行标签栏与顶部按钮真实承接顶栏渐进模糊与渐变遮罩。
        val renderTitleRow: @Composable (Color, Backdrop, State<Boolean>, () -> Float, Boolean) -> Unit =
            { containerColor, barBackdrop, visibleState, alphaProvider, reportBounds ->
                val veiledTitleBackdrop = if (BlurEffectsEnabled && platformUseVeiledAppBarBackdrop) {
                    rememberAppBarVeiledBackdrop(
                        scrollFraction = {
                            when (tab) {
                                0 -> pagerTopBarScrollAlpha(
                                    pagerState = feedPager,
                                    pageCount = feedTabs.size,
                                    density = pageDensity,
                                ) { idx ->
                                    feedTabs.getOrNull(idx)?.let { feedScrollStates.stateFor(it).topBarScrollPx() } ?: 0f
                                }

                                1 -> pagerTopBarScrollAlpha(
                                    pagerState = dynamicPager,
                                    pageCount = DynamicFilters.size,
                                    density = pageDensity,
                                ) { idx ->
                                    DynamicFilters.getOrNull(idx)?.first?.let(dynamicScrollStates::scrollPxFor) ?: 0f
                                }

                                else -> AppBarBlurOverlayDefaults.scrollAlpha(meListState.topBarScrollPx(), pageDensity)
                            }
                        },
                        containerColor = containerColor,
                        upstream = backdrop,
                    )
                } else {
                    null
                }
                CompositionLocalProvider(
                    LocalBackdrop provides if (BlurEffectsEnabled) {
                        if (feedPanelCovering) searchBackdrop else (veiledTitleBackdrop ?: barBackdrop)
                    } else {
                        null
                    },
                    LocalEdgeToEdge provides true,
                    LocalTransitionFastGlass provides (
                        platformReduceExitRouteBlur && feedPanelCovering && (!searchExpanded || !searchPanelSettled)
                        ),
                ) {
                    PinnedBarDensity {
                        val searchBarDensity = LocalDensity.current
                        val shellBlurEnabled = BlurEffectsEnabled
                        ExitSnapshotHost(
                            exiting = freezeStaticForOrbMinimize,
                            hasSurfaceView = false,
                            rasterizeScale = orbFreezeScale,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .chromeLayerVisibility(visible = visibleState, alphaProvider = alphaProvider)
                                .then(if (reportBounds) Modifier else Modifier.clearAndSetSemantics {}),
                        ) {
                            MainTitleRow(
                                tab = tab,
                                nav = nav,
                                collapsed = collapsed,
                                feedCollapsed = feedCollapsedFraction,
                                dynamicCollapsed = dynamicCollapsedFraction,
                                avatarUrl = account?.face,
                                accountMid = account?.mid,
                                onAvatarClick = { nav.setTab(ME_TAB_INDEX) },
                                topBarShortcuts = homeTopBarShortcuts,
                                searchState = searchState,
                                onQueryChange = searchViewModel::onQueryChange,
                                searchExpanded = searchExpanded,
                                onSearchOpen = openFeedSearch,
                                onSearchCancel = cancelFeedSearch,
                                onSearchSubmit = submitHomeSearch,
                                showingResults = searchTransition.filtersVisible,
                                onTabChange = searchViewModel::setTab,
                                onSortMenuOpen = { sortMenuExpanded = true },
                                onEditProfile = {
                                    if (account == null) showToast(context, "登录后可用")
                                    else editProfileOpen = true
                                },
                                feedTabs = feedTabs,
                                feedTabLabels = feedTabLabels,
                                feedPager = feedPager,
                                onSegment = onCapsuleSegment,
                                onFeedReselect = { feedRefreshTick++ },
                                rankingSectionIndex = rankingSectionIndex,
                                onRankingSectionSelect = onRankingSectionSelect,
                                rankingSectionStyle = rankingSectionStyle,
                                rankingSectionArrow = rankingSectionArrow,
                                singleRowFeedTopBar = singleRowFeedTopBar,
                                onFeedRefresh = { feedRefreshTick++ },
                                panelAlpha = {
                                    if (shellBlurEnabled) {
                                        panelAlpha.value * AppBarBlurOverlayDefaults.scrollAlpha(searchListState.topBarScrollPx(), searchBarDensity)
                                    } else {
                                        panelAlpha.value
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {}
                                    .then(
                                        if (reportBounds && feedPanelCovering) {
                                            Modifier.reportTopBarBottom(topBarBounds)
                                        } else {
                                            Modifier
                                        },
                                    ),
                                feedSelectedSegment = if (segmentTapDriven) segment else feedPager.targetPage,
                            )
                        }
                        // 排序圆钮的菜单宿主：圆钮画在 FeedTitleRow 的胶囊行里，这里只把锚点落到它身上。
                        if (reportBounds && feedPanelCovering && showingResults) {
                            SearchSortMenuHost(
                                expanded = sortMenuExpanded,
                                onExpandedChange = { sortMenuExpanded = it },
                                state = searchState,
                                viewModel = searchViewModel,
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                        }
                    }
                }
            }
        renderTitleRow(userPageBg, mainBarBackdrop, baseChromeVisible, baseChromeAlpha, baseReportsBounds)
        if (!userIsDark) {
            BiliCoTheme(darkMode = 2) {
                renderTitleRow(
                    BangumiCinemaBackground,
                    darkMainBarBackdrop,
                    darkChromeVisible,
                    darkChromeAlpha,
                    darkReportsBounds,
                )
            }
        }

        DynamicPublishOverlay(
            container = container,
            composerOpen = dynamicComposerOpen,
            onDismissComposer = { dynamicComposerOpen = false },
            onPublished = { dynamicRefreshTick++ },
        )
        ProfileEditHost(open = editProfileOpen, container = container, nav = nav, onDismiss = { editProfileOpen = false })
    }

    val inHomeSearchResults =
        nav.stack.count { !it.exiting } == 1 && tab == 0 && searchExpanded && searchState.submitted.isNotBlank()
    if (inHomeSearchResults) {
        PlatformBackHandler {
            searchViewModel.onQueryChange("")
        }
    }
}

private val ChromeShadowOutsetDp = 56.dp

/**
 * 连同溢出组件布局边界的悬浮外阴影一起做透明度过渡。
 *
 * `graphicsLayer { alpha < 1f }` 即便 `clip = false`，在 `0f < alpha < 1f` 期间也会隐式分配一张
 * 按节点布局边界（如 44dp 顶栏高度）裁切的离屏层，把右上角圆形玻璃按钮向下扩散的外阴影硬截成
 * 半透明灰色矩形色块。用外扩 `56.dp` 阴影余量的 `saveLayer` 替代，静止态 `alpha >= 1f` 直接绘制零离屏开销。
 */
internal fun Modifier.unclippedShadowOpacity(alphaProvider: () -> Float): Modifier = drawWithCache {
    val paint = Paint()
    val outset = ceil(ChromeShadowOutsetDp.toPx())
    val bounds = Rect(-outset, -outset, size.width + outset, size.height + outset)
    onDrawWithContent {
        val opacity = alphaProvider().coerceIn(0f, 1f)
        if (opacity >= 0.999f) {
            drawContent()
        } else if (opacity > 0.001f) {
            paint.alpha = opacity
            drawContext.canvas.saveLayer(bounds, paint)
            try {
                drawContent()
            } finally {
                drawContext.canvas.restore()
            }
        }
    }
}

/**
 * 保持浅/深双层外壳始终热挂载与已测量，避免滑动切入/切出首帧冷组合或卸载 COUI 玻璃组件导致掉帧；
 * 不可见时在 placement 阶段跳过 place，彻底免除 GPU 绘制、Backdrop 模糊采样与触摸命中测试，
 * 且状态读取完全隔离在 placement / draw 阶段，不触发外壳任何重组。
 */
private fun Modifier.chromeLayerVisibility(
    visible: State<Boolean>,
    alphaProvider: () -> Float,
): Modifier = this
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            if (visible.value) {
                placeable.place(0, 0)
            }
        }
    }
    .unclippedShadowOpacity(alphaProvider)
