package com.frost.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import java.net.URLEncoder
import java.util.UUID

class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val session: GeckoSession,
    initialUrl: String = ""
) {
    var title by mutableStateOf("New Tab")
    var url by mutableStateOf(initialUrl)
    var isHome by mutableStateOf(initialUrl.isEmpty())
    var progress by mutableIntStateOf(0)
    var isLoading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
}

class TabManager(private val runtime: GeckoRuntime) {
    val tabs = mutableStateListOf<BrowserTab>()
    var activeIndex by mutableIntStateOf(0)
        private set

    val activeTab: BrowserTab
        get() = tabs[activeIndex]

    init {
        createTab()
    }

    fun createTab(initialUrl: String = ""): BrowserTab {
        val session = GeckoSession().apply { open(runtime) }
        val tab = BrowserTab(session = session, initialUrl = initialUrl)

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (!url.isNullOrBlank()) {
                    tab.url = url
                    tab.isHome = false
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                tab.canGoBack = canGoBack
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) tab.title = title
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onProgressChange(session: GeckoSession, progress: Int) {
                tab.progress = progress
                tab.isLoading = progress in 1..99
            }
        }

        tabs.getOrNull(activeIndex)?.session?.setActive(false)
        tabs.add(tab)
        activeIndex = tabs.lastIndex
        session.setActive(true)

        if (initialUrl.isNotBlank()) {
            loadInput(initialUrl)
        }
        return tab
    }

    fun selectTab(index: Int) {
        if (index !in tabs.indices || index == activeIndex) return
        tabs[activeIndex].session.setActive(false)
        activeIndex = index
        tabs[activeIndex].session.setActive(true)
    }

    fun closeTab(index: Int) {
        if (tabs.size == 1) {
            activeTab.isHome = true
            activeTab.url = ""
            activeTab.title = "New Tab"
            return
        }
        val removed = tabs.removeAt(index)
        removed.session.close()
        activeIndex = activeIndex.coerceAtMost(tabs.lastIndex)
        tabs[activeIndex].session.setActive(true)
    }

    fun loadInput(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        val targetUrl = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${URLEncoder.encode(trimmed, "UTF-8")}"
        }
        activeTab.isHome = false
        activeTab.url = targetUrl
        activeTab.session.loadUri(targetUrl)
    }
}
