package erl.bilico.feature.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import erl.bilico.data.model.FeedVideo
import erl.bilico.data.repository.FeedRepository
import erl.bilico.data.session.SessionRepository
import erl.bilico.data.settings.SettingsRepository
import erl.bilico.data.util.VideoAspectCache
import erl.bilico.platform.PlatformContext
import erl.bilico.platform.currentTimeMillis
import erl.bilico.ui.components.awaitChoreographyAndSpin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 确保 isRefreshing=true 至少被 Compose 观察到数帧，避免同帧合流导致下拉刷新停在「刷新中…」。 */
private const val MinRefreshIndicatorMillis = 120L

data class FeedUiState(
    val items: List<FeedVideo> = emptyList(),
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isEnd: Boolean = false,
    val error: String? = null,
    /** 最近一次刷新插到列表最前面的新内容条数；0 表示这次没有拼接出新的边界。 */
    val refreshInsertedCount: Int = 0,
    /** 每完成一次刷新加一；列表据此把位置拉回新内容顶部。 */
    val refreshSerial: Int = 0,
)

class FeedViewModel(
    private val repository: FeedRepository,
    private val settings: SettingsRepository,
    private val session: SessionRepository,
    context: PlatformContext,
) : ViewModel() {

    private val _state = MutableStateFlow(FeedUiState())
    val state: StateFlow<FeedUiState> = _state.asStateFlow()

    private var nextPage = 1
    private var inFlight = false
    private var refreshFlagRaisedAtMs = 0L

    init {
        FeedCache.attach(context)
        val cached = FeedCache.load(session.mid(), settings.feedSource.value)
        if (cached != null) {
            // 先把上次的内容原样摆出来，不转圈；要不要后台拉新看设置。
            nextPage = 2
            _state.value = FeedUiState(items = cached, isInitialLoading = false)
            cached.forEach { VideoAspectCache.recordIfAbsent(it.bvid, it.aspect) }
            enrichVideoAspectsAsync(cached)
        }
        if (cached == null || settings.feed.refreshOnLaunch.value) refresh(silent = true)
        viewModelScope.launch {
            settings.feedSource.drop(1).collect {
                // 切换 App 端 / 网页端推荐源后重置列表并按新源加载。
                nextPage = 1
                inFlight = false
                _state.value = FeedUiState(isInitialLoading = true)
                refresh(silent = true)
            }
        }
    }

    private fun remainingRefreshHoldMs(): Long {
        if (!_state.value.isRefreshing) return 0L
        val elapsed = currentTimeMillis() - refreshFlagRaisedAtMs
        return (MinRefreshIndicatorMillis - elapsed).coerceAtLeast(0L)
    }

    /** [silent] 为真时不显示下拉刷新头：启动时在缓存内容底下悄悄拉新。 */
    fun refresh(
        silent: Boolean = false,
        minimumSpinMillis: Long = 0L,
        minAfterBarrierMillis: Long = 0L,
        waitBeforeCommit: (suspend () -> Long?)? = null,
    ) {
        if (inFlight) return
        if (!silent && !_state.value.isRefreshing) {
            refreshFlagRaisedAtMs = currentTimeMillis()
        }
        inFlight = true
        val startedAt = currentTimeMillis()
        _state.update {
            it.copy(
                isInitialLoading = silent && it.items.isEmpty(),
                isRefreshing = !silent,
                error = null,
            )
        }
        viewModelScope.launch {
            settings.loaded.first { it }
            val knownIds = _state.value.items.mapTo(HashSet()) { it.bvid }
            val result = repository.recommend(1, count = settings.feed.refreshCount.value, excludeBvids = knownIds)
            if (!silent && _state.value.items.isNotEmpty()) {
                awaitChoreographyAndSpin(startedAt, minimumSpinMillis, minAfterBarrierMillis, waitBeforeCommit)
            }
            result
                .onSuccess { list ->
                    nextPage = 2
                    val delayMs = remainingRefreshHoldMs()
                    _state.update { current ->
                        val oldItems = current.items
                        val nextRefreshing = if (delayMs > 0L) current.isRefreshing else false
                        if (oldItems.isEmpty()) {
                            current.copy(
                                items = list,
                                refreshInsertedCount = 0,
                                refreshSerial = current.refreshSerial + 1,
                                isInitialLoading = false,
                                isRefreshing = nextRefreshing,
                                isEnd = list.isEmpty(),
                            )
                        } else {
                            // 刷新不清空列表：只把这次真正新增的稿件叠到最前面，
                            // 拼接边界留给列表画「回到顶部」的占位。
                            val knownIds = oldItems.mapTo(HashSet()) { it.bvid }
                            val fresh = list
                                .filterNot { it.bvid in knownIds }
                                .distinctBy { it.bvid }
                            current.copy(
                                items = fresh + oldItems,
                                refreshInsertedCount = fresh.size,
                                refreshSerial = current.refreshSerial + 1,
                                isInitialLoading = false,
                                isRefreshing = nextRefreshing,
                                isEnd = false,
                            )
                        }
                    }
                    saveCache()
                    enrichUpProfilesAsync(list)
                    enrichVideoAspectsAsync(list)
                    if (delayMs > 0L) {
                        delay(delayMs)
                        _state.update { it.copy(isRefreshing = false) }
                    }
                }
                .onFailure { error ->
                    val delayMs = remainingRefreshHoldMs()
                    _state.update {
                        it.copy(
                            isInitialLoading = false,
                            isRefreshing = if (delayMs > 0L) it.isRefreshing else false,
                            error = if (silent && !it.isRefreshing && it.items.isNotEmpty()) it.error else error.message ?: "推荐加载失败",
                        )
                    }
                    if (delayMs > 0L) {
                        delay(delayMs)
                        _state.update { it.copy(isRefreshing = false) }
                    }
                }
            inFlight = false
        }
    }

    fun loadMore() {
        val current = _state.value
        if (inFlight || current.isEnd || current.items.isEmpty()) return
        inFlight = true
        _state.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            val page = nextPage
            val knownIds = current.items.mapTo(HashSet()) { it.bvid }
            repository.recommend(page, excludeBvids = knownIds)
                .onSuccess { list ->
                    val delayMs = remainingRefreshHoldMs()
                    if (list.isEmpty()) {
                        _state.update {
                            it.copy(
                                isLoadingMore = false,
                                isRefreshing = if (delayMs > 0L) it.isRefreshing else false,
                                isEnd = true,
                            )
                        }
                    } else {
                        nextPage = page + 1
                        _state.update {
                            it.copy(
                                items = (it.items + list).distinctBy { video -> video.bvid },
                                isLoadingMore = false,
                                isRefreshing = if (delayMs > 0L) it.isRefreshing else false,
                            )
                        }
                        saveCache()
                        enrichUpProfilesAsync(list)
                        enrichVideoAspectsAsync(list)
                    }
                    if (delayMs > 0L) {
                        delay(delayMs)
                        _state.update { it.copy(isRefreshing = false) }
                    }
                }
                .onFailure {
                    // 翻页失败保留已有内容，下次滚动再试。
                    val delayMs = remainingRefreshHoldMs()
                    _state.update {
                        it.copy(
                            isLoadingMore = false,
                            isRefreshing = if (delayMs > 0L) it.isRefreshing else false,
                        )
                    }
                    if (delayMs > 0L) {
                        delay(delayMs)
                        _state.update { it.copy(isRefreshing = false) }
                    }
                }
            inFlight = false
        }
    }

    private fun enrichUpProfilesAsync(videos: List<FeedVideo>) {
        val missingMids = videos.asSequence()
            .filter { it.upFace.isBlank() && it.upMid > 0L }
            .map { it.upMid }
            .distinct()
            .toList()
        if (missingMids.isEmpty()) return
        viewModelScope.launch {
            val profiles = repository.fetchMissingUpProfiles(missingMids)
            if (profiles.isEmpty()) return@launch
            applyVideoEnrichment { video ->
                if (video.upFace.isNotBlank() || video.upMid <= 0L) return@applyVideoEnrichment null
                val profile = profiles[video.upMid] ?: return@applyVideoEnrichment null
                video.copy(
                    upFace = profile.face,
                    officialType = if (video.officialType == -1) profile.officialType else video.officialType,
                )
            }
        }
    }

    private fun enrichVideoAspectsAsync(videos: List<FeedVideo>) {
        val missingBvids = videos.asSequence()
            .filter { it.aspect <= 0f && it.bvid.isNotBlank() }
            .map { it.bvid }
            .distinct()
            .toList()
        if (missingBvids.isEmpty()) return
        viewModelScope.launch {
            val cachedAspects = buildMap {
                missingBvids.forEach { bvid ->
                    val cached = VideoAspectCache.resolve(bvid)
                    if (cached > 0f) put(bvid, cached)
                }
            }
            if (cachedAspects.isNotEmpty()) {
                applyVideoEnrichment { video ->
                    if (video.aspect > 0f) return@applyVideoEnrichment null
                    val aspect = cachedAspects[video.bvid] ?: return@applyVideoEnrichment null
                    video.copy(aspect = aspect)
                }
            }
            val remaining = missingBvids.filterNot { it in cachedAspects }
            if (remaining.isEmpty()) return@launch
            val fetched = repository.fetchMissingVideoAspects(remaining)
            if (fetched.isEmpty()) return@launch
            applyVideoEnrichment { video ->
                if (video.aspect > 0f) return@applyVideoEnrichment null
                val aspect = fetched[video.bvid] ?: return@applyVideoEnrichment null
                video.copy(aspect = aspect)
            }
        }
    }

    private fun applyVideoEnrichment(transform: (FeedVideo) -> FeedVideo?) {
        var updatedAny = false
        _state.update { current ->
            var changed = false
            val updated = current.items.map { video ->
                val enriched = transform(video)
                if (enriched != null) {
                    changed = true
                    enriched
                } else {
                    video
                }
            }
            updatedAny = changed
            if (changed) current.copy(items = updated) else current
        }
        if (updatedAny) saveCache()
    }

    private fun saveCache() {
        FeedCache.save(session.mid(), settings.feedSource.value, _state.value.items)
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }
}
