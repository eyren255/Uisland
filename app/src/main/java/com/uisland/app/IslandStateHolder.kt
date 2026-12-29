package com.uisland.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object IslandStateHolder {
    private val lock = Any()
    private val queue = mutableListOf<IslandActivity>()

    private val _activity = MutableStateFlow<IslandActivity>(IslandActivity.Idle)
    val activity: StateFlow<IslandActivity> = _activity.asStateFlow()

    private val _secondaryActivity = MutableStateFlow<IslandActivity?>(null)
    val secondaryActivity: StateFlow<IslandActivity?> = _secondaryActivity.asStateFlow()

    private val _expanded = MutableStateFlow(false)
    val expanded: StateFlow<Boolean> = _expanded.asStateFlow()

    private val _replyMode = MutableStateFlow(false)
    val replyMode: StateFlow<Boolean> = _replyMode.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _calibrating = MutableStateFlow(false)
    val calibrating: StateFlow<Boolean> = _calibrating.asStateFlow()

    private val _wakePulse = MutableStateFlow(false)
    val wakePulse: StateFlow<Boolean> = _wakePulse.asStateFlow()

    private fun syncFlowsLocked() {
        _activity.value = queue.firstOrNull() ?: IslandActivity.Idle
        _secondaryActivity.value = queue.getOrNull(1)
    }

    fun setCalibrating(active: Boolean) {
        _calibrating.value = active
    }

    fun setWakePulse(active: Boolean) {
        _wakePulse.value = active
    }

    /** Inserts respecting priority so low-priority events (Charging/Notification) never knock an active Call off top. */
    fun setActivity(activity: IslandActivity) {
        synchronized(lock) {
            if (activity is IslandActivity.Idle) {
                queue.clear()
                syncFlowsLocked()
                _expanded.value = false
                _replyMode.value = false
                return
            }
            queue.removeAll { it::class == activity::class }
            val currentTop = queue.firstOrNull()
            if (currentTop == null || activity.priority >= currentTop.priority) {
                queue.add(0, activity)
            } else {
                val insertAt = queue.indexOfFirst { it.priority <= activity.priority }.takeIf { it >= 0 } ?: queue.size
                queue.add(insertAt, activity)
            }
            syncFlowsLocked()
        }
    }

    /** Updates an existing activity in-place without stealing focus, or inserts behind higher-priority items. */
    fun upsertActivity(activity: IslandActivity) {
        synchronized(lock) {
            if (activity is IslandActivity.Idle) return
            val idx = queue.indexOfFirst { it::class == activity::class }
            if (idx >= 0) {
                queue[idx] = activity
            } else {
                queue.add(activity)
            }
            syncFlowsLocked()
        }
    }

    fun updateMusicAccent(title: String, color: Int) {
        synchronized(lock) {
            val idx = queue.indexOfFirst { it is IslandActivity.Music && it.title == title }
            if (idx >= 0) {
                queue[idx] = (queue[idx] as IslandActivity.Music).copy(accentColor = color)
                syncFlowsLocked()
            }
        }
    }

    fun updateMusicLyrics(title: String, lyrics: List<LyricLine>) {
        synchronized(lock) {
            val idx = queue.indexOfFirst { it is IslandActivity.Music && it.title == title }
            if (idx >= 0) {
                queue[idx] = (queue[idx] as IslandActivity.Music).copy(syncedLyrics = lyrics)
                syncFlowsLocked()
            }
        }
    }

    fun swapPrimarySecondary() {
        synchronized(lock) {
            if (queue.size < 2) return
            val second = queue.removeAt(1)
            queue.add(0, second)
            syncFlowsLocked()
            _expanded.value = false
            _replyMode.value = false
        }
    }

    fun cycleActivity(forward: Boolean = true) {
        synchronized(lock) {
            if (queue.size <= 1) {
                queue.clear()
                syncFlowsLocked()
                _expanded.value = false
                _replyMode.value = false
                return
            }
            if (forward) {
                queue.add(queue.removeAt(0))
            } else {
                queue.add(0, queue.removeAt(queue.lastIndex))
            }
            syncFlowsLocked()
            _expanded.value = false
            _replyMode.value = false
        }
    }

    fun setExpanded(expanded: Boolean) {
        _expanded.value = expanded
        if (!expanded) _replyMode.value = false
    }

    fun toggleExpanded() {
        setExpanded(!_expanded.value)
    }

    fun setReplyMode(enabled: Boolean) {
        _replyMode.value = enabled
        if (enabled) _expanded.value = true
    }

    fun setLocked(locked: Boolean) {
        _isLocked.value = locked
        if (locked) {
            _replyMode.value = false
            _expanded.value = false
        }
    }

    fun dismissCurrent() {
        synchronized(lock) {
            if (queue.isEmpty()) return
            queue.removeAt(0)
            syncFlowsLocked()
            _expanded.value = false
            _replyMode.value = false
        }
    }

    fun removeByKey(key: String) {
        synchronized(lock) {
            if (queue.removeAll { it.key == key }) {
                syncFlowsLocked()
                if (_activity.value is IslandActivity.Idle) {
                    _expanded.value = false
                    _replyMode.value = false
                }
            }
        }
    }

    fun clearIf(predicate: (IslandActivity) -> Boolean) {
        synchronized(lock) {
            val removed = queue.removeAll(predicate)
            if (removed || predicate(_activity.value)) {
                syncFlowsLocked()
                if (_activity.value is IslandActivity.Idle) {
                    _expanded.value = false
                    _replyMode.value = false
                }
            }
        }
    }
}
